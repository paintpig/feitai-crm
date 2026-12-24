package com.feitai.crm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class InventoryConcurrencyIntegrationTests {

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void concurrentDeductionsCannotOversellAndAreVisibleAcrossConnections() throws Exception {
        Long materialId = jdbc.queryForObject(
                "SELECT id FROM erp_material WHERE deleted = 0 ORDER BY id LIMIT 1",
                Long.class);
        Long warehouseId = jdbc.queryForObject(
                "SELECT id FROM erp_warehouse WHERE deleted = 0 ORDER BY id LIMIT 1",
                Long.class);
        Long userId = jdbc.queryForObject(
                "SELECT id FROM sys_user WHERE username = 'admin' AND deleted = 0",
                Long.class);
        String batchNo = "CONC-" + UUID.randomUUID().toString().replace("-", "");
        String bizNo = "TEST-" + batchNo;

        try {
            inventoryService.changeStockExact(
                    materialId,
                    warehouseId,
                    0L,
                    batchNo,
                    new BigDecimal("10"),
                    new BigDecimal("2.50"),
                    "CONCURRENCY_TEST",
                    bizNo,
                    0L,
                    userId,
                    "并发测试初始库存");

            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            Callable<Boolean> deduction = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    inventoryService.changeStockExact(
                            materialId,
                            warehouseId,
                            0L,
                            batchNo,
                            new BigDecimal("-7"),
                            BigDecimal.ZERO,
                            "CONCURRENCY_TEST",
                            bizNo,
                            0L,
                            userId,
                            "并发扣减");
                    return true;
                } catch (ApiException exception) {
                    if (exception.getStatus() == HttpStatus.CONFLICT) {
                        return false;
                    }
                    throw exception;
                }
            };

            ExecutorService executor = Executors.newFixedThreadPool(2);
            try {
                Future<Boolean> first = executor.submit(deduction);
                Future<Boolean> second = executor.submit(deduction);
                assertTrue(ready.await(5, TimeUnit.SECONDS), "并发扣减线程未就绪");
                start.countDown();

                int successes = (first.get(15, TimeUnit.SECONDS) ? 1 : 0)
                        + (second.get(15, TimeUnit.SECONDS) ? 1 : 0);
                assertEquals(1, successes, "只能有一个并发扣减成功");
            } finally {
                executor.shutdownNow();
            }

            BigDecimal quantity = jdbc.queryForObject(
                    "SELECT quantity FROM inv_stock "
                            + "WHERE material_id = ? AND warehouse_id = ? "
                            + "AND location_id = 0 AND batch_no = ?",
                    BigDecimal.class,
                    materialId,
                    warehouseId,
                    batchNo);
            assertEquals(0, new BigDecimal("3").compareTo(quantity));
            assertEquals(2, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM inv_stock_log "
                            + "WHERE material_id = ? AND warehouse_id = ? AND batch_no = ?",
                    Integer.class,
                    materialId,
                    warehouseId,
                    batchNo));
        } finally {
            jdbc.update(
                    "DELETE FROM inv_stock_log WHERE material_id = ? AND warehouse_id = ? "
                            + "AND batch_no = ?",
                    materialId,
                    warehouseId,
                    batchNo);
            jdbc.update(
                    "DELETE FROM inv_stock WHERE material_id = ? AND warehouse_id = ? "
                            + "AND location_id = 0 AND batch_no = ?",
                    materialId,
                    warehouseId,
                    batchNo);
        }
    }
}
