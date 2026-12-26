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
class ProductionIntegrationTest {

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

    private long createItem(String token, String code, String name, String type, double cost, Long supplierId) throws Exception {
        String body = """
                {
                  "itemCode": "%s",
                  "itemName": "%s",
                  "itemType": "%s",
                  "unit": "PCS",
                  "standardCost": %s,
                  "defaultSupplierId": %s
                }
                """.formatted(code, name, type, cost, supplierId != null ? supplierId : "null");
        MvcResult res = mockMvc.perform(post("/api/v1/inventory/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").asLong();
    }

    @Test
    void threeLevelBomCycleDetectionMrpAndParentChildWorkOrderFlowShouldWork() throws Exception {
        String token = loginAsAdmin();

        // 1. Create Supplier & 3-level items: FG-PUMP -> SF-ROTOR -> RM-COPPER
        MvcResult supRes = mockMvc.perform(post("/api/v1/procurement/suppliers")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "supplierCode": "SUP-COPPER",
                                  "supplierName": "江西铜业供应商"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").asLong();

        long rmCopperId = createItem(token, "RM-COPPER-01", "紫铜线圈", "RAW_MATERIAL", 15.0, supplierId);
        long sfRotorId = createItem(token, "SF-ROTOR-01", "电机转子半成品", "SEMI_FINISHED", 40.0, null);
        long fgPumpId = createItem(token, "FG-PUMP-01", "工业水泵成品", "FINISHED", 120.0, null);

        // 2. Create 2 BOMs: SF-ROTOR needs 2 RM-COPPER; FG-PUMP needs 1 SF-ROTOR
        mockMvc.perform(post("/api/v1/production/boms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bomCode": "BOM-SF-ROTOR",
                                  "productItemId": %d,
                                  "items": [
                                    { "materialItemId": %d, "qtyPerUnit": 2, "scrapRate": 0 }
                                  ]
                                }
                                """.formatted(sfRotorId, rmCopperId)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/production/boms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bomCode": "BOM-FG-PUMP",
                                  "productItemId": %d,
                                  "items": [
                                    { "materialItemId": %d, "qtyPerUnit": 1, "scrapRate": 0 }
                                  ]
                                }
                                """.formatted(fgPumpId, sfRotorId)))
                .andExpect(status().isOk());

        // 3. Cycle Detection: SF-ROTOR referencing FG-PUMP must fail with 40003
        mockMvc.perform(post("/api/v1/production/boms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bomCode": "BOM-CYCLE-TEST",
                                  "productItemId": %d,
                                  "isDefault": false,
                                  "items": [
                                    { "materialItemId": %d, "qtyPerUnit": 1 }
                                  ]
                                }
                                """.formatted(sfRotorId, fgPumpId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40003));

        // 4. BOM Tree endpoint returns 3 levels
        mockMvc.perform(get("/api/v1/production/boms/tree/" + fgPumpId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemCode").value("FG-PUMP-01"))
                .andExpect(jsonPath("$.data.children[0].itemCode").value("SF-ROTOR-01"))
                .andExpect(jsonPath("$.data.children[0].children[0].itemCode").value("RM-COPPER-01"));

        // 5. Seed 20 SF-ROTOR in stock, then plan 100 FG-PUMP -> MRP needs 80 SF-ROTOR and 160 RM-COPPER
        mockMvc.perform(post("/api/v1/inventory/stocks/inbound")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "itemId": %d, "qty": 20, "remark": "半成品期初库存" }
                                """.formatted(sfRotorId)))
                .andExpect(status().isOk());

        MvcResult planRes = mockMvc.perform(post("/api/v1/production/plans")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "remark": "100台工业水泵计划",
                                  "items": [
                                    { "productItemId": %d, "planQty": 100 }
                                  ]
                                }
                                """.formatted(fgPumpId)))
                .andExpect(status().isOk())
                .andReturn();
        long planId = objectMapper.readTree(planRes.getResponse().getContentAsString()).path("data").asLong();

        mockMvc.perform(post("/api/v1/production/plans/" + planId + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/production/plans/" + planId + "/approve")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        MvcResult mrpRes = mockMvc.perform(post("/api/v1/production/plans/" + planId + "/release")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.workOrderIds.length()").value(2))
                .andExpect(jsonPath("$.data.purchaseOrderIds.length()").value(1))
                .andReturn();

        JsonNode mrpData = objectMapper.readTree(mrpRes.getResponse().getContentAsString()).path("data");
        long mainWoId = mrpData.path("workOrderIds").get(0).asLong();
        long childWoId = mrpData.path("workOrderIds").get(1).asLong();
        long mrpPoId = mrpData.path("purchaseOrderIds").get(0).asLong();
        assertThat(mrpData.path("rawMaterialShortages").path(String.valueOf(rmCopperId)).decimalValue())
                .isEqualByComparingTo("160");

        // 6. Release main WO and try to start before child WO completes -> must fail with 40901
        mockMvc.perform(post("/api/v1/production/work-orders/" + mainWoId + "/release")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/production/work-orders/" + mainWoId + "/start")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40901));

        // 7. Approve & receive MRP PO (160 RM-COPPER)
        mockMvc.perform(post("/api/v1/procurement/orders/" + mrpPoId + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/procurement/orders/" + mrpPoId + "/approve")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        MvcResult poDetail = mockMvc.perform(get("/api/v1/procurement/orders/" + mrpPoId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        long poItemId = objectMapper.readTree(poDetail.getResponse().getContentAsString())
                .path("data").path("items").get(0).path("id").asLong();

        mockMvc.perform(post("/api/v1/procurement/receipts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "poId": %d,
                                  "items": [ { "poItemId": %d, "receiveQty": 160 } ]
                                }
                                """.formatted(mrpPoId, poItemId)))
                .andExpect(status().isOk());

        // 8. Execute child WO: release -> start -> process log -> exception (PAUSED) -> resolve (IN_PROGRESS) -> complete -> QC (80 qualified)
        mockMvc.perform(post("/api/v1/production/work-orders/" + childWoId + "/release")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/production/work-orders/" + childWoId + "/start")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/production/work-orders/" + childWoId + "/process-logs")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "stageName": "绕线装配", "outputQty": 80, "remark": "正常" }
                                """))
                .andExpect(status().isOk());

        MvcResult exRes = mockMvc.perform(post("/api/v1/production/work-orders/" + childWoId + "/exceptions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "severity": "CRITICAL", "exceptionType": "OVERHEAT", "description": "主轴温度偏高", "pauseWorkOrder": true }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long exId = objectMapper.readTree(exRes.getResponse().getContentAsString()).path("data").asLong();

        mockMvc.perform(get("/api/v1/production/work-orders/" + childWoId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.workOrder.status").value("PAUSED"));

        mockMvc.perform(post("/api/v1/production/work-orders/" + childWoId + "/exceptions/" + exId + "/resolve")
                        .param("resolutionNote", "更换冷却液并复位")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/production/work-orders/" + childWoId + "/complete")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/production/work-orders/" + childWoId + "/qc")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "inspectedQty": 80, "qualifiedQty": 80, "scrapQty": 0 }
                                """))
                .andExpect(status().isOk());

        // 9. Now main WO can pick 100 SF-ROTOR, complete, and QC 95 qualified + 5 scrap
        mockMvc.perform(post("/api/v1/production/work-orders/" + mainWoId + "/start")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/production/work-orders/" + mainWoId + "/complete")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/production/work-orders/" + mainWoId + "/qc")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "inspectedQty": 100, "qualifiedQty": 95, "scrapQty": 5, "defectReason": "外壳划痕" }
                                """))
                .andExpect(status().isOk());

        // Verify finished goods stock = 95 (5 scrap not stocked), semi-finished = 0, raw = 0
        InvStock fgStock = TenantContext.runWithTenant(1001L, () -> inventoryFacade.getStockRequired(fgPumpId));
        InvStock sfStock = TenantContext.runWithTenant(1001L, () -> inventoryFacade.getStockRequired(sfRotorId));
        InvStock rmStock = TenantContext.runWithTenant(1001L, () -> inventoryFacade.getStockRequired(rmCopperId));
        assertThat(fgStock.getAvailableQty()).isEqualByComparingTo("95");
        assertThat(sfStock.getAvailableQty()).isEqualByComparingTo("0");
        assertThat(rmStock.getAvailableQty()).isEqualByComparingTo("0");

        // Verify production plan auto-transitioned to COMPLETED
        mockMvc.perform(get("/api/v1/production/plans/" + planId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.plan.status").value("COMPLETED"));
    }
}
