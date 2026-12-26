package com.nexus.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.system.dto.EquipmentSaveRequest;
import com.nexus.erp.system.entity.MdEquipment;
import com.nexus.erp.system.entity.MdProductionLine;
import com.nexus.erp.system.mapper.MdEquipmentMapper;
import com.nexus.erp.system.mapper.MdProductionLineMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class MdEquipmentService {

    private static final Set<String> VALID_STATUSES = Set.of("RUNNING", "IDLE", "MAINTENANCE", "FAULT");

    private final MdEquipmentMapper equipmentMapper;
    private final MdProductionLineMapper lineMapper;

    public PageResult<MdEquipment> page(PageQuery query, Long workshopId, Long lineId, String keyword, String status) {
        LambdaQueryWrapper<MdEquipment> wrapper = new LambdaQueryWrapper<>();
        if (workshopId != null) {
            wrapper.eq(MdEquipment::getWorkshopId, workshopId);
        }
        if (lineId != null) {
            wrapper.eq(MdEquipment::getLineId, lineId);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(MdEquipment::getDeviceCode, keyword)
                    .or().like(MdEquipment::getDeviceName, keyword));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(MdEquipment::getStatus, status);
        }
        wrapper.orderByDesc(MdEquipment::getId);
        return PageResult.of(equipmentMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(EquipmentSaveRequest request) {
        validateLineAndWorkshop(request.getWorkshopId(), request.getLineId());
        String status = StringUtils.hasText(request.getStatus()) ? request.getStatus() : "IDLE";
        validateStatus(status);

        Long exists = equipmentMapper.selectCount(
                new LambdaQueryWrapper<MdEquipment>().eq(MdEquipment::getDeviceCode, request.getDeviceCode())
        );
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.DUPLICATE_RESOURCE, "Device code already exists");
        }
        MdEquipment entity = new MdEquipment();
        entity.setWorkshopId(request.getWorkshopId());
        entity.setLineId(request.getLineId());
        entity.setDeviceCode(request.getDeviceCode());
        entity.setDeviceName(request.getDeviceName());
        entity.setDeviceType(request.getDeviceType());
        entity.setModel(request.getModel());
        entity.setStatus(status);
        equipmentMapper.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, EquipmentSaveRequest request) {
        MdEquipment entity = equipmentMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Equipment not found");
        }
        validateLineAndWorkshop(request.getWorkshopId(), request.getLineId());
        entity.setWorkshopId(request.getWorkshopId());
        entity.setLineId(request.getLineId());
        entity.setDeviceName(request.getDeviceName());
        entity.setDeviceType(request.getDeviceType());
        entity.setModel(request.getModel());
        if (StringUtils.hasText(request.getStatus())) {
            validateStatus(request.getStatus());
            entity.setStatus(request.getStatus());
        }
        equipmentMapper.updateById(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, String status) {
        validateStatus(status);
        MdEquipment entity = equipmentMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Equipment not found");
        }
        entity.setStatus(status);
        equipmentMapper.updateById(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        equipmentMapper.deleteById(id);
    }

    private void validateLineAndWorkshop(Long workshopId, Long lineId) {
        MdProductionLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Production line not found");
        }
        if (!line.getWorkshopId().equals(workshopId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "Production line does not belong to the specified workshop");
        }
    }

    private void validateStatus(String status) {
        if (!VALID_STATUSES.contains(status)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "Invalid equipment status: " + status);
        }
    }
}
