package com.nexus.erp.sales.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.sales.dto.SalShipmentCreateRequest;
import com.nexus.erp.sales.dto.SalShipmentDetailVO;
import com.nexus.erp.sales.entity.SalShipment;
import com.nexus.erp.sales.service.SalShipmentService;
import com.nexus.erp.system.audit.OperationLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sales/shipments")
@RequiredArgsConstructor
public class SalShipmentController {

    private final SalShipmentService shipmentService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('sales:shipment:view')")
    public R<PageResult<SalShipment>> page(@Valid PageQuery query,
                                           @RequestParam(required = false) Long customerId,
                                           @RequestParam(required = false) Long soId,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(required = false) String keyword) {
        return R.ok(shipmentService.page(query, customerId, soId, status, keyword));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('sales:shipment:view')")
    public R<SalShipmentDetailVO> detail(@PathVariable Long id) {
        return R.ok(shipmentService.detail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('sales:shipment:create')")
    @OperationLog(module = "sales", action = "shipment:create")
    public R<Long> ship(@Valid @RequestBody SalShipmentCreateRequest request) {
        return R.ok(shipmentService.ship(request));
    }

    @PostMapping("/{id}/sign")
    @PreAuthorize("@ss.hasPerm('sales:shipment:create')")
    @OperationLog(module = "sales", action = "shipment:sign")
    public R<Void> sign(@PathVariable Long id) {
        shipmentService.sign(id);
        return R.ok();
    }
}
