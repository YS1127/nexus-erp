package com.nexus.erp.finance.controller;

import com.nexus.erp.common.api.R;
import com.nexus.erp.finance.dto.ProductRankingVO;
import com.nexus.erp.finance.dto.ReceivableAgingVO;
import com.nexus.erp.finance.dto.RegionDistributionVO;
import com.nexus.erp.finance.dto.ReportOverviewVO;
import com.nexus.erp.finance.dto.ReportTrendPointVO;
import com.nexus.erp.finance.service.FinReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/finance/reports")
@RequiredArgsConstructor
public class FinReportController {

    private final FinReportService reportService;

    @GetMapping("/overview")
    @PreAuthorize("@ss.hasPerm('finance:report:view')")
    public R<ReportOverviewVO> overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return R.ok(reportService.overview(startDate, endDate));
    }

    @GetMapping("/trends")
    @PreAuthorize("@ss.hasPerm('finance:report:view')")
    public R<List<ReportTrendPointVO>> trends(
            @RequestParam(defaultValue = "MONTH") String granularity,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return R.ok(reportService.trends(granularity, startDate, endDate));
    }

    @GetMapping("/product-ranking")
    @PreAuthorize("@ss.hasPerm('finance:report:view')")
    public R<List<ProductRankingVO>> productRanking(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "10") int limit) {
        return R.ok(reportService.productRanking(startDate, endDate, limit));
    }

    @GetMapping("/region-distribution")
    @PreAuthorize("@ss.hasPerm('finance:report:view')")
    public R<List<RegionDistributionVO>> regionDistribution(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return R.ok(reportService.regionDistribution(startDate, endDate));
    }

    @GetMapping("/receivable-aging")
    @PreAuthorize("@ss.hasPerm('finance:report:view')")
    public R<ReceivableAgingVO> receivableAging() {
        return R.ok(reportService.receivableAging());
    }
}
