package com.nexus.erp.common.id;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;

@Component
public class JdbcSegmentAllocator implements SegmentAllocator {

    private static final int DEFAULT_STEP = 10000;

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate requiresNewTx;

    public JdbcSegmentAllocator(JdbcTemplate jdbcTemplate, PlatformTransactionManager transactionManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public Segment allocate(String bizTag) {
        return requiresNewTx.execute(status -> {
            int updated = jdbcTemplate.update(
                    "UPDATE sys_id_segment SET max_id = max_id + step, updated_at = CURRENT_TIMESTAMP WHERE biz_tag = ?",
                    bizTag
            );
            if (updated == 0) {
                try {
                    jdbcTemplate.update(
                            "INSERT INTO sys_id_segment (biz_tag, max_id, step, description, updated_at) VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)",
                            bizTag, DEFAULT_STEP, DEFAULT_STEP, "Auto-initialized segment for " + bizTag
                    );
                    return new Segment(1L, DEFAULT_STEP, DEFAULT_STEP);
                } catch (DuplicateKeyException ignored) {
                    jdbcTemplate.update(
                            "UPDATE sys_id_segment SET max_id = max_id + step, updated_at = CURRENT_TIMESTAMP WHERE biz_tag = ?",
                            bizTag
                    );
                }
            }
            Map<String, Object> row = jdbcTemplate.queryForMap(
                    "SELECT max_id, step FROM sys_id_segment WHERE biz_tag = ?",
                    bizTag
            );
            long maxId = ((Number) row.get("max_id")).longValue();
            int step = ((Number) row.get("step")).intValue();
            long minId = maxId - step + 1;
            return new Segment(minId, maxId, step);
        });
    }
}
