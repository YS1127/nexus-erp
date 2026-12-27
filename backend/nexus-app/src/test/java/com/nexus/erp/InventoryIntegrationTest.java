package com.nexus.erp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexus.erp.common.context.TenantContext;
import com.nexus.erp.common.exception.BizException;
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

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InventoryIntegrationTest {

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
    void stockEngineConcurrencyAlertAndStocktakeShouldWorkCorrectly() throws Exception {
        String token = loginAsAdmin();

        // 1. Create Finished Item with safetyStock = 50
        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "itemCode": "FG-MOTOR-01",
                                  "itemName": "伺服电机标准型",
                                  "itemType": "FINISHED",
                                  "category": "电机",
                                  "unit": "PCS",
                                  "standardCost": 120.00,
                                  "salePrice": 260.00,
                                  "safetyStock": 50
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        long itemId = objectMapper.readTree(itemRes.getResponse().getContentAsString()).path("data").asLong();

        // 2. Manual inbound 100 units
        mockMvc.perform(post("/api/v1/inventory/stocks/inbound")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "itemId": %d,
                                  "qty": 100,
                                  "unitCost": 120.00,
                                  "remark": "期初入库"
                                }
                                """.formatted(itemId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        // 3. Multi-threaded concurrent lock test: 20 threads each locking 10 units out of 100 available
        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger failCount = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    TenantContext.runWithTenant(1001L, () -> {
                        inventoryFacade.lockStock(itemId, new BigDecimal("10"), "TEST", 1L, "LOCK-TEST");
                        return null;
                    });
                    successCount.incrementAndGet();
                } catch (BizException ex) {
                    failCount.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        done.await();
        pool.shutdownNow();

        assertThat(successCount.get()).isEqualTo(10);
        assertThat(failCount.get()).isEqualTo(10);

        InvStock afterLock = TenantContext.runWithTenant(1001L, () -> inventoryFacade.getStockRequired(itemId));
        assertThat(afterLock.getTotalQty()).isEqualByComparingTo("100");
        assertThat(afterLock.getLockedQty()).isEqualByComparingTo("100");
        assertThat(afterLock.getAvailableQty()).isEqualByComparingTo("0");
        assertThat(afterLock.getAvailableQty().add(afterLock.getLockedQty()))
                .isEqualByComparingTo(afterLock.getTotalQty());

        // 4. Safety stock alert should now trigger (available 0 < safetyStock 50)
        mockMvc.perform(get("/api/v1/inventory/stocks/alerts")
                        .param("keyword", "FG-MOTOR-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].itemCode").value("FG-MOTOR-01"))
                .andExpect(jsonPath("$.data[0].belowSafety").value(true));

        // 5. Release 60 locked and deduct 40 locked -> total = 60, available = 60, locked = 0
        TenantContext.runWithTenant(1001L, () -> {
            inventoryFacade.unlockStock(itemId, new BigDecimal("60"), "TEST", 1L, "UNLOCK-TEST");
            inventoryFacade.deductLockedStock(itemId, new BigDecimal("40"), "SALES_OUT", "TEST", 1L, "SO-TEST", "发货扣减");
            return null;
        });

        InvStock afterDeduct = TenantContext.runWithTenant(1001L, () -> inventoryFacade.getStockRequired(itemId));
        assertThat(afterDeduct.getTotalQty()).isEqualByComparingTo("60");
        assertThat(afterDeduct.getAvailableQty()).isEqualByComparingTo("60");
        assertThat(afterDeduct.getLockedQty()).isEqualByComparingTo("0");

        // 6. Stocktake gain: book=60, actual=65 -> diff=+5 -> approve -> total=65, available=65
        MvcResult stRes = mockMvc.perform(post("/api/v1/inventory/stocktakes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "remark": "月末盘点",
                                  "items": [
                                    { "itemId": %d, "actualQty": 65 }
                                  ]
                                }
                                """.formatted(itemId)))
                .andExpect(status().isOk())
                .andReturn();
        long stocktakeId = objectMapper.readTree(stRes.getResponse().getContentAsString()).path("data").asLong();

        mockMvc.perform(post("/api/v1/inventory/stocktakes/" + stocktakeId + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/inventory/stocktakes/" + stocktakeId + "/approve")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        InvStock afterStocktake = TenantContext.runWithTenant(1001L, () -> inventoryFacade.getStockRequired(itemId));
        assertThat(afterStocktake.getTotalQty()).isEqualByComparingTo("65");
        assertThat(afterStocktake.getAvailableQty()).isEqualByComparingTo("65");

        // 7. Verify transaction ledger has 3 records (MANUAL_IN, SALES_OUT, STOCKTAKE_GAIN)
        mockMvc.perform(get("/api/v1/inventory/stocks/txns")
                        .param("itemId", String.valueOf(itemId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3));
    }
}
