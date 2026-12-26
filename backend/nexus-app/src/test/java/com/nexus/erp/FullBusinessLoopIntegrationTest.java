package com.nexus.erp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

/**
 * End-to-end 7-step business closed-loop test (1,000-unit product order):
 * 1. Sales Order (1000 units) -> approve
 * 2. Production Plan -> approve -> release MRP (main WO, child WO, MRP PO draft)
 * 3. Approve MRP PO -> receive raw materials -> auto-creates AP
 * 4. Execute child WO -> QC inbound -> execute main WO -> QC inbound (1000 finished)
 * 5. Batch shipments (400 + 600) -> auto-creates 2 ARs -> SO becomes SHIPPED
 * 6. Partial/full receipts for ARs -> SO auto-becomes COMPLETED; pay AP -> AP becomes PAID
 * 7. Query Business Analytics Reports (overview, trends, product-ranking, region-distribution, receivable-aging)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FullBusinessLoopIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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

    private long createItem(String token, String code, String name, String type, double cost, double price, Long supplierId) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/inventory/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "itemCode": "%s",
                                  "itemName": "%s",
                                  "itemType": "%s",
                                  "unit": "PCS",
                                  "standardCost": %s,
                                  "salePrice": %s,
                                  "defaultSupplierId": %s
                                }
                                """.formatted(code, name, type, cost, price, supplierId != null ? supplierId : "null")))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").asLong();
    }

    @Test
    void fullSevenStep1000UnitClosedLoopAndReportsShouldSucceed() throws Exception {
        String token = loginAsAdmin();

        // Master Data: Supplier, Customer, 3-level Items, 2 BOMs
        long supplierId = objectMapper.readTree(mockMvc.perform(post("/api/v1/procurement/suppliers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "supplierCode": "SUP-E2E-01", "supplierName": "华南精密材料", "paymentTermsDays": 30 }
                                """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").asLong();

        long customerId = objectMapper.readTree(mockMvc.perform(post("/api/v1/sales/customers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerCode": "CUST-E2E-01", "customerName": "华北新能源科技", "region": "华北", "creditDays": 30 }
                                """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").asLong();

        long rmId = createItem(token, "E2E-RM-01", "稀土磁钢", "RAW_MATERIAL", 10.0, 0.0, supplierId);
        long sfId = createItem(token, "E2E-SF-01", "定子组件", "SEMI_FINISHED", 30.0, 0.0, null);
        long fgId = createItem(token, "E2E-FG-01", "工业伺服驱动器", "FINISHED", 60.0, 100.0, null);

        mockMvc.perform(post("/api/v1/production/boms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "bomCode": "BOM-E2E-SF", "productItemId": %d, "items": [{ "materialItemId": %d, "qtyPerUnit": 2 }] }
                                """.formatted(sfId, rmId)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/production/boms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "bomCode": "BOM-E2E-FG", "productItemId": %d, "items": [{ "materialItemId": %d, "qtyPerUnit": 1 }] }
                                """.formatted(fgId, sfId)))
                .andExpect(status().isOk());

        // Step 1: Sales Order for 1000 units @ 100.00 = 100,000.00 -> submit -> approve
        long soId = objectMapper.readTree(mockMvc.perform(post("/api/v1/sales/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": %d, "items": [{ "itemId": %d, "orderQty": 1000, "unitPrice": 100.00 }] }
                                """.formatted(customerId, fgId)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").asLong();

        mockMvc.perform(post("/api/v1/sales/orders/" + soId + "/submit").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/sales/orders/" + soId + "/approve").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        long soItemId = objectMapper.readTree(mockMvc.perform(get("/api/v1/sales/orders/" + soId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        // Step 2: Production Plan (1000) -> submit -> approve -> release MRP
        long planId = objectMapper.readTree(mockMvc.perform(post("/api/v1/production/plans")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "salesOrderId": %d, "items": [{ "productItemId": %d, "planQty": 1000 }] }
                                """.formatted(soId, fgId)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").asLong();

        mockMvc.perform(post("/api/v1/production/plans/" + planId + "/submit").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/production/plans/" + planId + "/approve").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        JsonNode mrp = objectMapper.readTree(mockMvc.perform(post("/api/v1/production/plans/" + planId + "/release")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        long mainWoId = mrp.path("workOrderIds").get(0).asLong();
        long childWoId = mrp.path("workOrderIds").get(1).asLong();
        long poId = mrp.path("purchaseOrderIds").get(0).asLong();

        // Step 3: Approve MRP PO (2000 RM @ 10 = 20,000) & receive -> auto-creates AP (20,000)
        mockMvc.perform(post("/api/v1/procurement/orders/" + poId + "/submit").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/procurement/orders/" + poId + "/approve").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        long poItemId = objectMapper.readTree(mockMvc.perform(get("/api/v1/procurement/orders/" + poId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        mockMvc.perform(post("/api/v1/procurement/receipts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "poId": %d, "items": [{ "poItemId": %d, "receiveQty": 2000 }] }
                                """.formatted(poId, poItemId)))
                .andExpect(status().isOk());

        // Step 4: Execute child WO (1000 SF) -> QC -> Execute main WO (1000 FG) -> QC
        for (long woId : new long[]{childWoId, mainWoId}) {
            mockMvc.perform(post("/api/v1/production/work-orders/" + woId + "/release").header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());
            mockMvc.perform(post("/api/v1/production/work-orders/" + woId + "/start").header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());
            mockMvc.perform(post("/api/v1/production/work-orders/" + woId + "/complete").header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());
            mockMvc.perform(post("/api/v1/production/work-orders/" + woId + "/qc")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "inspectedQty": 1000, "qualifiedQty": 1000, "scrapQty": 0 }
                                    """))
                    .andExpect(status().isOk());
        }

        // Step 5: Batch Shipments (400 + 600) -> auto-creates 2 ARs (40,000 + 60,000)
        mockMvc.perform(post("/api/v1/sales/shipments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "soId": %d, "carrier": "德邦物流", "items": [{ "soItemId": %d, "shipQty": 400 }] }
                                """.formatted(soId, soItemId)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/sales/shipments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "soId": %d, "carrier": "德邦物流", "items": [{ "soItemId": %d, "shipQty": 600 }] }
                                """.formatted(soId, soItemId)))
                .andExpect(status().isOk());

        // Step 6: Verify 2 ARs created & write off in batches -> SO becomes COMPLETED
        JsonNode arRecords = objectMapper.readTree(mockMvc.perform(get("/api/v1/finance/receivables")
                        .param("soId", String.valueOf(soId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andReturn().getResponse().getContentAsString()).path("data").path("records");

        for (JsonNode ar : arRecords) {
            long arId = ar.path("id").asLong();
            double total = ar.path("totalAmount").asDouble();
            double half = total / 2.0;
            mockMvc.perform(post("/api/v1/finance/payments/receive")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "refId": %d, "amount": %s, "paymentMethod": "BANK_TRANSFER", "remark": "首笔回款" }
                                    """.formatted(arId, half)))
                    .andExpect(status().isOk());
            mockMvc.perform(post("/api/v1/finance/payments/receive")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "refId": %d, "amount": %s, "paymentMethod": "BANK_TRANSFER", "remark": "尾款结清" }
                                    """.formatted(arId, total - half)))
                    .andExpect(status().isOk());
        }

        // SO must now be COMPLETED
        mockMvc.perform(get("/api/v1/sales/orders/" + soId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.order.status").value("COMPLETED"));

        // Pay AP (20,000) -> AP becomes PAID
        long apId = objectMapper.readTree(mockMvc.perform(get("/api/v1/finance/payables")
                        .param("poId", String.valueOf(poId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andReturn().getResponse().getContentAsString()).path("data").path("records").get(0).path("id").asLong();

        mockMvc.perform(post("/api/v1/finance/payments/pay")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "refId": %d, "amount": 20000.00, "paymentMethod": "BANK_TRANSFER", "remark": "货款结清" }
                                """.formatted(apId)))
                .andExpect(status().isOk());

        // Step 7: Business Analytics Reports
        MvcResult overviewRes = mockMvc.perform(get("/api/v1/finance/reports/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        JsonNode overview = objectMapper.readTree(overviewRes.getResponse().getContentAsString()).path("data");
        assertThat(overview.path("salesRevenue").decimalValue()).isGreaterThanOrEqualTo(new java.math.BigDecimal("100000.00"));
        assertThat(overview.path("grossProfit").decimalValue()).isGreaterThan(java.math.BigDecimal.ZERO);

        mockMvc.perform(get("/api/v1/finance/reports/trends")
                        .param("granularity", "MONTH")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isNotEmpty());

        mockMvc.perform(get("/api/v1/finance/reports/product-ranking")
                        .param("limit", "5")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].itemCode").value("E2E-FG-01"))
                .andExpect(jsonPath("$.data[0].grossMarginPct").value(40.00));

        mockMvc.perform(get("/api/v1/finance/reports/region-distribution")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].region").value("华北"));

        mockMvc.perform(get("/api/v1/finance/reports/receivable-aging")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }
}
