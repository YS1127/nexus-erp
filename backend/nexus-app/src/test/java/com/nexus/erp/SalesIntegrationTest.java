package com.nexus.erp;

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
class SalesIntegrationTest {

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
    void salesOrderLockPartialShipmentReturnAndCancelUnlockShouldWork() throws Exception {
        String token = loginAsAdmin();

        // 1. Create Customer
        MvcResult custRes = mockMvc.perform(post("/api/v1/sales/customers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerCode": "CUST-EAST-01",
                                  "customerName": "华东智能装备集团",
                                  "region": "华东",
                                  "contactName": "王总",
                                  "phone": "13811112222",
                                  "creditDays": 30
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long customerId = objectMapper.readTree(custRes.getResponse().getContentAsString()).path("data").asLong();

        // 2. Create Finished Item & inbound 60 units
        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "itemCode": "FG-VALVE-01",
                                  "itemName": "高压电动阀",
                                  "itemType": "FINISHED",
                                  "unit": "PCS",
                                  "standardCost": 100.00,
                                  "salePrice": 200.00
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long itemId = objectMapper.readTree(itemRes.getResponse().getContentAsString()).path("data").asLong();

        mockMvc.perform(post("/api/v1/inventory/stocks/inbound")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "itemId": %d, "qty": 60, "unitCost": 100.00, "remark": "初始成品库存" }
                                """.formatted(itemId)))
                .andExpect(status().isOk());

        // 3. Create SO for 100 units -> submit -> approve (locks 60 available)
        MvcResult soRes = mockMvc.perform(post("/api/v1/sales/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": %d,
                                  "orderDate": "2026-12-26",
                                  "items": [
                                    { "itemId": %d, "orderQty": 100, "unitPrice": 200.00 }
                                  ]
                                }
                                """.formatted(customerId, itemId)))
                .andExpect(status().isOk())
                .andReturn();
        long soId = objectMapper.readTree(soRes.getResponse().getContentAsString()).path("data").asLong();

        mockMvc.perform(post("/api/v1/sales/orders/" + soId + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/sales/orders/" + soId + "/approve")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        InvStock afterApprove = TenantContext.runWithTenant(1001L, () -> inventoryFacade.getStockRequired(itemId));
        assertThat(afterApprove.getTotalQty()).isEqualByComparingTo("60");
        assertThat(afterApprove.getLockedQty()).isEqualByComparingTo("60");
        assertThat(afterApprove.getAvailableQty()).isEqualByComparingTo("0");

        MvcResult soDetail = mockMvc.perform(get("/api/v1/sales/orders/" + soId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        long soItemId = objectMapper.readTree(soDetail.getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        // 4. Batch shipment #1 (40 units from locked) -> SO becomes PARTIAL_SHIPPED
        MvcResult sh1Res = mockMvc.perform(post("/api/v1/sales/shipments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "soId": %d,
                                  "carrier": "顺丰快运",
                                  "trackingNo": "SF100001",
                                  "items": [ { "soItemId": %d, "shipQty": 40 } ]
                                }
                                """.formatted(soId, soItemId)))
                .andExpect(status().isOk())
                .andReturn();
        long sh1Id = objectMapper.readTree(sh1Res.getResponse().getContentAsString()).path("data").asLong();

        mockMvc.perform(post("/api/v1/sales/shipments/" + sh1Id + "/sign")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // 5. Inbound 40 newly produced units -> Batch shipment #2 (60 = 20 locked + 40 available) -> SO becomes SHIPPED
        mockMvc.perform(post("/api/v1/inventory/stocks/inbound")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "itemId": %d, "qty": 40, "unitCost": 100.00, "remark": "新产成品入库" }
                                """.formatted(itemId)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/sales/shipments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "soId": %d,
                                  "carrier": "顺丰快运",
                                  "trackingNo": "SF100002",
                                  "items": [ { "soItemId": %d, "shipQty": 60 } ]
                                }
                                """.formatted(soId, soItemId)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/sales/orders/" + soId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.status").value("SHIPPED"));

        InvStock afterShip = TenantContext.runWithTenant(1001L, () -> inventoryFacade.getStockRequired(itemId));
        assertThat(afterShip.getTotalQty()).isEqualByComparingTo("0");
        assertThat(afterShip.getLockedQty()).isEqualByComparingTo("0");
        assertThat(afterShip.getAvailableQty()).isEqualByComparingTo("0");

        // 6. Sales Return of 10 units -> submit -> approve -> stock returns to 10
        MvcResult srRes = mockMvc.perform(post("/api/v1/sales/returns")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "soId": %d,
                                  "reason": "包装破损退回",
                                  "items": [ { "soItemId": %d, "returnQty": 10 } ]
                                }
                                """.formatted(soId, soItemId)))
                .andExpect(status().isOk())
                .andReturn();
        long srId = objectMapper.readTree(srRes.getResponse().getContentAsString()).path("data").asLong();

        mockMvc.perform(post("/api/v1/sales/returns/" + srId + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/sales/returns/" + srId + "/approve")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        InvStock afterReturn = TenantContext.runWithTenant(1001L, () -> inventoryFacade.getStockRequired(itemId));
        assertThat(afterReturn.getTotalQty()).isEqualByComparingTo("10");
        assertThat(afterReturn.getAvailableQty()).isEqualByComparingTo("10");

        // 7. Cancel an APPROVED SO releases its locked stock
        MvcResult so2Res = mockMvc.perform(post("/api/v1/sales/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": %d,
                                  "items": [ { "itemId": %d, "orderQty": 5, "unitPrice": 200.00 } ]
                                }
                                """.formatted(customerId, itemId)))
                .andExpect(status().isOk())
                .andReturn();
        long so2Id = objectMapper.readTree(so2Res.getResponse().getContentAsString()).path("data").asLong();

        mockMvc.perform(post("/api/v1/sales/orders/" + so2Id + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/sales/orders/" + so2Id + "/approve")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/sales/orders/" + so2Id + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        InvStock afterCancel = TenantContext.runWithTenant(1001L, () -> inventoryFacade.getStockRequired(itemId));
        assertThat(afterCancel.getLockedQty()).isEqualByComparingTo("0");
        assertThat(afterCancel.getAvailableQty()).isEqualByComparingTo("10");
    }
}
