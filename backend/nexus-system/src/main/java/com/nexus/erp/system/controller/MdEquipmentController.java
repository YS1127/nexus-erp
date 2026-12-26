package com.nexus.erp.system.controller;

import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.api.R;
import com.nexus.erp.system.audit.OperationLog;
import com.nexus.erp.system.dto.EquipmentSaveRequest;
import com.nexus.erp.system.entity.MdEquipment;
import com.nexus.erp.system.service.MdEquipmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/system/equipments")
@RequiredArgsConstructor
public class MdEquipmentController {

    private final MdEquipmentService equipmentService;

    @GetMapping
    @PreAuthorize("@ss.hasPerm('master:equipment:view')")
    public R<PageResult<MdEquipment>> page(@Valid PageQuery query,
                                           @RequestParam(required = false) Long workshopId,
                                           @RequestParam(required = false) Long lineId,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String status) {
        return R.ok(equipmentService.page(query, workshopId, lineId, keyword, status));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPerm('master:equipment:create')")
    @OperationLog(module = "master", action = "equipment:create")
    public R<Long> create(@Valid @RequestBody EquipmentSaveRequest request) {
        return R.ok(equipmentService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('master:equipment:update')")
    @OperationLog(module = "master", action = "equipment:update")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody EquipmentSaveRequest request) {
        equipmentService.update(id, request);
        return R.ok();
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("@ss.hasPerm('master:equipment:update')")
    @OperationLog(module = "master", action = "equipment:update-status")
    public R<Void> updateStatus(@PathVariable Long id, @RequestParam String status) {
        equipmentService.updateStatus(id, status);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPerm('master:equipment:delete')")
    @OperationLog(module = "master", action = "equipment:delete")
    public R<Void> delete(@PathVariable Long id) {
        equipmentService.delete(id);
        return R.ok();
    }
}
