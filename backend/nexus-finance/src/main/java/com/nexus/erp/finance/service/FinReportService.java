package com.nexus.erp.finance.service;

import com.nexus.erp.common.context.TenantContext;
import com.nexus.erp.finance.dto.ProductRankingVO;
import com.nexus.erp.finance.dto.ReceivableAgingVO;
import com.nexus.erp.finance.dto.RegionDistributionVO;
import com.nexus.erp.finance.dto.ReportOverviewVO;
import com.nexus.erp.finance.dto.ReportTrendPointVO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class FinReportService {

    private final JdbcTemplate jdbcTemplate;

    public ReportOverviewVO overview(LocalDate startDate, LocalDate endDate) {
        Long tenantId = TenantContext.getTenantId();
        LocalDateTime start = resolveStart(startDate);
        LocalDateTime end = resolveEnd(endDate);

        BigDecimal procurementCost = querySum(
                "SELECT COALESCE(SUM(total_amount), 0) FROM pur_receipt WHERE tenant_id = ? AND deleted = 0 AND received_at BETWEEN ? AND ?",
                tenantId, Timestamp.valueOf(start), Timestamp.valueOf(end)
        );

        BigDecimal prodStdCost = querySum(
                "SELECT COALESCE(SUM(qualified_qty * standard_unit_cost_snapshot), 0) FROM prod_work_order WHERE tenant_id = ? AND deleted = 0 AND status = 'COMPLETED' AND completed_at BETWEEN ? AND ?",
                tenantId, Timestamp.valueOf(start), Timestamp.valueOf(end)
        );

        BigDecimal prodActualMatCost = querySum(
                """
                SELECT COALESCE(SUM(m.picked_qty * m.unit_cost_snapshot), 0)
                FROM prod_work_order_material m
                INNER JOIN prod_work_order w ON m.wo_id = w.id AND m.tenant_id = w.tenant_id
                WHERE w.tenant_id = ? AND w.deleted = 0 AND w.status = 'COMPLETED' AND w.completed_at BETWEEN ? AND ?
                """,
                tenantId, Timestamp.valueOf(start), Timestamp.valueOf(end)
        );

        BigDecimal salesRevenue = querySum(
                """
                SELECT COALESCE(SUM(si.amount), 0)
                FROM sal_shipment_item si
                INNER JOIN sal_shipment s ON si.shipment_id = s.id AND si.tenant_id = s.tenant_id
                WHERE s.tenant_id = ? AND s.deleted = 0 AND s.shipped_at BETWEEN ? AND ?
                """,
                tenantId, Timestamp.valueOf(start), Timestamp.valueOf(end)
        );

        BigDecimal salesCost = querySum(
                """
                SELECT COALESCE(SUM(si.ship_qty * si.unit_cost_snapshot), 0)
                FROM sal_shipment_item si
                INNER JOIN sal_shipment s ON si.shipment_id = s.id AND si.tenant_id = s.tenant_id
                WHERE s.tenant_id = ? AND s.deleted = 0 AND s.shipped_at BETWEEN ? AND ?
                """,
                tenantId, Timestamp.valueOf(start), Timestamp.valueOf(end)
        );

        BigDecimal salesReturnAmount = querySum(
                "SELECT COALESCE(SUM(total_amount), 0) FROM sal_return WHERE tenant_id = ? AND deleted = 0 AND status = 'APPROVED' AND approved_at BETWEEN ? AND ?",
                tenantId, Timestamp.valueOf(start), Timestamp.valueOf(end)
        );

        BigDecimal netRevenue = salesRevenue.subtract(salesReturnAmount);
        BigDecimal grossProfit = netRevenue.subtract(salesCost).setScale(2, RoundingMode.HALF_UP);
        BigDecimal grossMarginPct = netRevenue.compareTo(BigDecimal.ZERO) > 0
                ? grossProfit.multiply(BigDecimal.valueOf(100)).divide(netRevenue, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal arUnpaid = querySum(
                "SELECT COALESCE(SUM(unpaid_amount), 0) FROM fin_receivable WHERE tenant_id = ? AND deleted = 0 AND status IN ('UNPAID', 'PARTIAL_PAID')",
                tenantId
        );
        BigDecimal apUnpaid = querySum(
                "SELECT COALESCE(SUM(unpaid_amount), 0) FROM fin_payable WHERE tenant_id = ? AND deleted = 0 AND status IN ('UNPAID', 'PARTIAL_PAID')",
                tenantId
        );

        ReportOverviewVO vo = new ReportOverviewVO();
        vo.setProcurementCost(procurementCost.setScale(2, RoundingMode.HALF_UP));
        vo.setProductionStandardCost(prodStdCost.setScale(2, RoundingMode.HALF_UP));
        vo.setProductionActualMaterialCost(prodActualMatCost.setScale(2, RoundingMode.HALF_UP));
        vo.setSalesRevenue(salesRevenue.setScale(2, RoundingMode.HALF_UP));
        vo.setSalesReturnAmount(salesReturnAmount.setScale(2, RoundingMode.HALF_UP));
        vo.setNetSalesRevenue(netRevenue.setScale(2, RoundingMode.HALF_UP));
        vo.setSalesCost(salesCost.setScale(2, RoundingMode.HALF_UP));
        vo.setGrossProfit(grossProfit);
        vo.setGrossMarginPct(grossMarginPct);
        vo.setArTotalUnpaid(arUnpaid.setScale(2, RoundingMode.HALF_UP));
        vo.setApTotalUnpaid(apUnpaid.setScale(2, RoundingMode.HALF_UP));
        vo.setAvgCollectionDays(computeAvgCollectionDays(tenantId));
        return vo;
    }

    public List<ReportTrendPointVO> trends(String granularity, LocalDate startDate, LocalDate endDate) {
        Long tenantId = TenantContext.getTenantId();
        LocalDateTime start = resolveStart(startDate);
        LocalDateTime end = resolveEnd(endDate);
        String gran = granularity != null ? granularity.toUpperCase() : "MONTH";

        Map<String, BigDecimal[]> buckets = new TreeMap<>();

        // Procurement receipts
        List<Map<String, Object>> purRows = jdbcTemplate.queryForList(
                "SELECT received_at, total_amount FROM pur_receipt WHERE tenant_id = ? AND deleted = 0 AND received_at BETWEEN ? AND ?",
                tenantId, Timestamp.valueOf(start), Timestamp.valueOf(end)
        );
        for (Map<String, Object> row : purRows) {
            LocalDate d = toLocalDate(row.get("received_at"));
            String key = formatPeriod(d, gran);
            BigDecimal[] vals = buckets.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            vals[0] = vals[0].add(toBigDecimal(row.get("total_amount")));
        }

        // Sales shipments (revenue & gross profit)
        List<Map<String, Object>> salRows = jdbcTemplate.queryForList(
                """
                SELECT s.shipped_at, si.amount, (si.ship_qty * si.unit_cost_snapshot) AS cost_amt
                FROM sal_shipment_item si
                INNER JOIN sal_shipment s ON si.shipment_id = s.id AND si.tenant_id = s.tenant_id
                WHERE s.tenant_id = ? AND s.deleted = 0 AND s.shipped_at BETWEEN ? AND ?
                """,
                tenantId, Timestamp.valueOf(start), Timestamp.valueOf(end)
        );
        for (Map<String, Object> row : salRows) {
            LocalDate d = toLocalDate(row.get("shipped_at"));
            String key = formatPeriod(d, gran);
            BigDecimal rev = toBigDecimal(row.get("amount"));
            BigDecimal cost = toBigDecimal(row.get("cost_amt"));
            BigDecimal[] vals = buckets.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            vals[1] = vals[1].add(rev);
            vals[2] = vals[2].add(rev.subtract(cost));
        }

        List<ReportTrendPointVO> result = new ArrayList<>();
        for (Map.Entry<String, BigDecimal[]> entry : buckets.entrySet()) {
            BigDecimal[] v = entry.getValue();
            result.add(new ReportTrendPointVO(
                    entry.getKey(),
                    v[0].setScale(2, RoundingMode.HALF_UP),
                    v[1].setScale(2, RoundingMode.HALF_UP),
                    v[2].setScale(2, RoundingMode.HALF_UP)
            ));
        }
        return result;
    }

    public List<ProductRankingVO> productRanking(LocalDate startDate, LocalDate endDate, int limit) {
        Long tenantId = TenantContext.getTenantId();
        LocalDateTime start = resolveStart(startDate);
        LocalDateTime end = resolveEnd(endDate);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT si.item_id, i.item_code, i.item_name,
                       COALESCE(SUM(si.ship_qty), 0) AS shipped_qty,
                       COALESCE(SUM(si.amount), 0) AS sales_revenue,
                       COALESCE(SUM(si.ship_qty * si.unit_cost_snapshot), 0) AS sales_cost
                FROM sal_shipment_item si
                INNER JOIN sal_shipment s ON si.shipment_id = s.id AND si.tenant_id = s.tenant_id
                INNER JOIN inv_item i ON si.item_id = i.id AND si.tenant_id = i.tenant_id
                WHERE s.tenant_id = ? AND s.deleted = 0 AND s.shipped_at BETWEEN ? AND ?
                GROUP BY si.item_id, i.item_code, i.item_name
                """,
                tenantId, Timestamp.valueOf(start), Timestamp.valueOf(end)
        );

        return rows.stream().map(row -> {
            BigDecimal rev = toBigDecimal(row.get("sales_revenue")).setScale(2, RoundingMode.HALF_UP);
            BigDecimal cost = toBigDecimal(row.get("sales_cost")).setScale(2, RoundingMode.HALF_UP);
            BigDecimal profit = rev.subtract(cost).setScale(2, RoundingMode.HALF_UP);
            BigDecimal margin = rev.compareTo(BigDecimal.ZERO) > 0
                    ? profit.multiply(BigDecimal.valueOf(100)).divide(rev, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            ProductRankingVO vo = new ProductRankingVO();
            vo.setItemId(((Number) row.get("item_id")).longValue());
            vo.setItemCode((String) row.get("item_code"));
            vo.setItemName((String) row.get("item_name"));
            vo.setShippedQty(toBigDecimal(row.get("shipped_qty")));
            vo.setSalesRevenue(rev);
            vo.setSalesCost(cost);
            vo.setGrossProfit(profit);
            vo.setGrossMarginPct(margin);
            return vo;
        })
                .sorted(Comparator.comparing(ProductRankingVO::getSalesRevenue).reversed())
                .limit(Math.max(1, limit))
                .toList();
    }

    public List<RegionDistributionVO> regionDistribution(LocalDate startDate, LocalDate endDate) {
        Long tenantId = TenantContext.getTenantId();
        LocalDateTime start = resolveStart(startDate);
        LocalDateTime end = resolveEnd(endDate);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT COALESCE(o.region_snapshot, '未分类') AS region,
                       COUNT(DISTINCT o.id) AS order_count,
                       COALESCE(SUM(si.amount), 0) AS sales_revenue,
                       COALESCE(SUM(si.amount - si.ship_qty * si.unit_cost_snapshot), 0) AS gross_profit
                FROM sal_shipment_item si
                INNER JOIN sal_shipment s ON si.shipment_id = s.id AND si.tenant_id = s.tenant_id
                INNER JOIN sal_order o ON s.so_id = o.id AND s.tenant_id = o.tenant_id
                WHERE s.tenant_id = ? AND s.deleted = 0 AND s.shipped_at BETWEEN ? AND ?
                GROUP BY COALESCE(o.region_snapshot, '未分类')
                """,
                tenantId, Timestamp.valueOf(start), Timestamp.valueOf(end)
        );

        return rows.stream().map(row -> {
            RegionDistributionVO vo = new RegionDistributionVO();
            vo.setRegion((String) row.get("region"));
            vo.setOrderCount(((Number) row.get("order_count")).longValue());
            vo.setSalesRevenue(toBigDecimal(row.get("sales_revenue")).setScale(2, RoundingMode.HALF_UP));
            vo.setGrossProfit(toBigDecimal(row.get("gross_profit")).setScale(2, RoundingMode.HALF_UP));
            return vo;
        })
                .sorted(Comparator.comparing(RegionDistributionVO::getSalesRevenue).reversed())
                .toList();
    }

    public ReceivableAgingVO receivableAging() {
        Long tenantId = TenantContext.getTenantId();
        LocalDate today = LocalDate.now();

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT unpaid_amount, due_date FROM fin_receivable WHERE tenant_id = ? AND deleted = 0 AND status IN ('UNPAID', 'PARTIAL_PAID')",
                tenantId
        );

        BigDecimal total = BigDecimal.ZERO;
        BigDecimal notOverdue = BigDecimal.ZERO;
        BigDecimal bucket0To30 = BigDecimal.ZERO;
        BigDecimal bucket31To60 = BigDecimal.ZERO;
        BigDecimal bucketOver60 = BigDecimal.ZERO;

        for (Map<String, Object> row : rows) {
            BigDecimal unpaid = toBigDecimal(row.get("unpaid_amount"));
            total = total.add(unpaid);
            LocalDate dueDate = toLocalDate(row.get("due_date"));
            if (dueDate == null || !dueDate.isBefore(today)) {
                notOverdue = notOverdue.add(unpaid);
            } else {
                long overdueDays = ChronoUnit.DAYS.between(dueDate, today);
                if (overdueDays <= 30) {
                    bucket0To30 = bucket0To30.add(unpaid);
                } else if (overdueDays <= 60) {
                    bucket31To60 = bucket31To60.add(unpaid);
                } else {
                    bucketOver60 = bucketOver60.add(unpaid);
                }
            }
        }

        ReceivableAgingVO vo = new ReceivableAgingVO();
        vo.setAvgCollectionDays(computeAvgCollectionDays(tenantId));
        vo.setTotalUnpaid(total.setScale(2, RoundingMode.HALF_UP));
        vo.setNotOverdueAmount(notOverdue.setScale(2, RoundingMode.HALF_UP));
        vo.setOverdue0To30Days(bucket0To30.setScale(2, RoundingMode.HALF_UP));
        vo.setOverdue31To60Days(bucket31To60.setScale(2, RoundingMode.HALF_UP));
        vo.setOverdueOver60Days(bucketOver60.setScale(2, RoundingMode.HALF_UP));
        return vo;
    }

    private BigDecimal computeAvgCollectionDays(Long tenantId) {
        List<Map<String, Object>> paidRows = jdbcTemplate.queryForList(
                "SELECT created_at, last_paid_at FROM fin_receivable WHERE tenant_id = ? AND deleted = 0 AND status = 'PAID' AND last_paid_at IS NOT NULL",
                tenantId
        );
        if (paidRows.isEmpty()) {
            return BigDecimal.ZERO;
        }
        long totalDays = 0;
        for (Map<String, Object> row : paidRows) {
            LocalDate created = toLocalDate(row.get("created_at"));
            LocalDate paid = toLocalDate(row.get("last_paid_at"));
            if (created != null && paid != null) {
                totalDays += Math.max(0, ChronoUnit.DAYS.between(created, paid));
            }
        }
        return BigDecimal.valueOf(totalDays).divide(BigDecimal.valueOf(paidRows.size()), 2, RoundingMode.HALF_UP);
    }

    private String formatPeriod(LocalDate date, String granularity) {
        if (date == null) {
            return "UNKNOWN";
        }
        return switch (granularity) {
            case "DAY" -> date.toString();
            case "WEEK" -> String.format("%d-W%02d", date.get(IsoFields.WEEK_BASED_YEAR), date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
            case "QUARTER" -> String.format("%d-Q%d", date.getYear(), date.get(IsoFields.QUARTER_OF_YEAR));
            case "YEAR" -> String.valueOf(date.getYear());
            default -> String.format("%d-%02d", date.getYear(), date.getMonthValue());
        };
    }

    private BigDecimal querySum(String sql, Object... args) {
        BigDecimal val = jdbcTemplate.queryForObject(sql, BigDecimal.class, args);
        return val != null ? val : BigDecimal.ZERO;
    }

    private BigDecimal toBigDecimal(Object val) {
        if (val == null) {
            return BigDecimal.ZERO;
        }
        if (val instanceof BigDecimal bd) {
            return bd;
        }
        return new BigDecimal(val.toString());
    }

    private LocalDate toLocalDate(Object val) {
        if (val == null) {
            return null;
        }
        if (val instanceof LocalDate ld) {
            return ld;
        }
        if (val instanceof LocalDateTime ldt) {
            return ldt.toLocalDate();
        }
        if (val instanceof Timestamp ts) {
            return ts.toLocalDateTime().toLocalDate();
        }
        if (val instanceof java.sql.Date sd) {
            return sd.toLocalDate();
        }
        return LocalDate.parse(val.toString().substring(0, 10));
    }

    private LocalDateTime resolveStart(LocalDate startDate) {
        return (startDate != null ? startDate : LocalDate.now().minusMonths(12)).atStartOfDay();
    }

    private LocalDateTime resolveEnd(LocalDate endDate) {
        return (endDate != null ? endDate : LocalDate.now().plusDays(1)).atTime(LocalTime.MAX);
    }
}
