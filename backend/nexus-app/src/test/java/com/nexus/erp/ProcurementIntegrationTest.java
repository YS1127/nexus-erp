package com.nexus.erp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexus.erp.common.context.TenantContext;
import com.nexus.erp.inventory.entity.InvStock;
import com.nexus.erp.inventory.facade.InventoryFacade;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProcurementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InventoryFacade inventoryFacade;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private String loginAsAdmin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "tenantCode": "DEMO",
                                  "username": "admin",
                                  "password": "Admin@123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    @Test
    void purchaseOrderApprovalPartialReceiptsAndReconciliationShouldWork() throws Exception {
        String token = loginAsAdmin();

        // 1. Create Supplier
        MvcResult supRes = mockMvc.perform(post("/api/v1/procurement/suppliers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplierCode": "SUP-STEEL-01",
                                  "supplierName": "宝钢特种钢材",
                                  "contactName": "李经理",
                                  "phone": "13900001111",
                                  "paymentTermsDays": 45
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").asLong();

        // 2. Create Raw Material Item
        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "itemCode": "RM-STEEL-BAR",
                                  "itemName": "合金钢棒料",
                                  "itemType": "RAW_MATERIAL",
                                  "unit": "KG",
                                  "standardCost": 25.00,
                                  "defaultSupplierId": %d
                                }
                                """.formatted(supplierId)))
                .andExpect(status().isOk())
                .andReturn();
        long itemId = objectMapper.readTree(itemRes.getResponse().getContentAsString()).path("data").asLong();

        // 3. Create PO (100 KG @ 25.00 = 2500.00)
        MvcResult poRes = mockMvc.perform(post("/api/v1/procurement/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplierId": %d,
                                  "expectedDate": "2027-01-15",
                                  "remark": "首批原料采购",
                                  "items": [
                                    { "itemId": %d, "orderQty": 100, "unitPrice": 25.00 }
                                  ]
                                }
                                """.formatted(supplierId, itemId)))
                .andExpect(status().isOk())
                .andReturn();
        long poId = objectMapper.readTree(poRes.getResponse().getContentAsString()).path("data").asLong();

        // Fetch PO detail to get poItemId
        MvcResult poDetailRes = mockMvc.perform(get("/api/v1/procurement/orders/" + poId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.order.totalAmount").value(2500.00))
                .andReturn();
        long poItemId = objectMapper.readTree(poDetailRes.getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        // 4. Submit -> Reject -> Resubmit -> Approve
        mockMvc.perform(post("/api/v1/procurement/orders/" + poId + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/procurement/orders/" + poId + "/reject")
                        .param("remark", "请确认交期")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/procurement/orders/" + poId + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/procurement/orders/" + poId + "/approve")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // 5. Partial Receipt #1 (40 KG) -> PO becomes PARTIAL_RECEIVED, stock becomes 40
        mockMvc.perform(post("/api/v1/procurement/receipts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "poId": %d,
                                  "remark": "第一批到货",
                                  "items": [
                                    { "poItemId": %d, "receiveQty": 40 }
                                  ]
                                }
                                """.formatted(poId, poItemId)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/procurement/orders/" + poId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.status").value("PARTIAL_RECEIVED"));

        // 6. Over-receipt attempt (70 > remaining 60) -> 400
        mockMvc.perform(post("/api/v1/procurement/receipts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "poId": %d,
                                  "items": [
                                    { "poItemId": %d, "receiveQty": 70 }
                                  ]
                                }
                                """.formatted(poId, poItemId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));

        // 7. Partial Receipt #2 (60 KG) -> PO becomes COMPLETED, stock becomes 100
        mockMvc.perform(post("/api/v1/procurement/receipts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "poId": %d,
                                  "remark": "尾批到货",
                                  "items": [
                                    { "poItemId": %d, "receiveQty": 60 }
                                  ]
                                }
                                """.formatted(poId, poItemId)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/procurement/orders/" + poId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.status").value("COMPLETED"));

        InvStock stock = TenantContext.runWithTenant(1001L, () -> inventoryFacade.getStockRequired(itemId));
        assertThat(stock.getTotalQty()).isEqualByComparingTo("100");
        assertThat(stock.getAvailableQty()).isEqualByComparingTo("100");

        // 8. Supplier Reconciliation
        mockMvc.perform(get("/api/v1/procurement/receipts/reconciliation")
                        .param("supplierId", String.valueOf(supplierId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].orderCount").value(1))
                .andExpect(jsonPath("$.data[0].receiptCount").value(2))
                .andExpect(jsonPath("$.data[0].totalOrderAmount").value(2500.00))
                .andExpect(jsonPath("$.data[0].totalReceivedAmount").value(2500.00))
                .andExpect(jsonPath("$.data[0].pendingReceiveAmount").value(0));
    }
}
