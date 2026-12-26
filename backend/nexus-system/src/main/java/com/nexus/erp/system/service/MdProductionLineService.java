package com.nexus.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.system.dto.ProductionLineSaveRequest;
import com.nexus.erp.system.entity.MdEquipment;
import com.nexus.erp.system.entity.MdProductionLine;
import com.nexus.erp.system.entity.MdWorkshop;
import com.nexus.erp.system.mapper.MdEquipmentMapper;
import com.nexus.erp.system.mapper.MdProductionLineMapper;
import com.nexus.erp.system.mapper.MdWorkshopMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MdProductionLineService {

    private final MdProductionLineMapper lineMapper;
    private final MdWorkshopMapper workshopMapper;
    private final MdEquipmentMapper equipmentMapper;

    public PageResult<MdProductionLine> page(PageQuery query, Long workshopId, String keyword, String status) {
        LambdaQueryWrapper<MdProductionLine> wrapper = new LambdaQueryWrapper<>();
        if (workshopId != null) {
            wrapper.eq(MdProductionLine::getWorkshopId, workshopId);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(MdProductionLine::getLineCode, keyword)
                    .or().like(MdProductionLine::getLineName, keyword));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(MdProductionLine::getStatus, status);
        }
        wrapper.orderByDesc(MdProductionLine::getId);
        return PageResult.of(lineMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public List<MdProductionLine> listByWorkshop(Long workshopId) {
        LambdaQueryWrapper<MdProductionLine> wrapper = new LambdaQueryWrapper<MdProductionLine>()
                .eq(MdProductionLine::getStatus, "ACTIVE");
        if (workshopId != null) {
            wrapper.eq(MdProductionLine::getWorkshopId, workshopId);
        }
        wrapper.orderByAsc(MdProductionLine::getLineCode);
        return lineMapper.selectList(wrapper);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ProductionLineSaveRequest request) {
        MdWorkshop workshop = workshopMapper.selectById(request.getWorkshopId());
        if (workshop == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Workshop not found");
        }
        Long exists = lineMapper.selectCount(
                new LambdaQueryWrapper<MdProductionLine>().eq(MdProductionLine::getLineCode, request.getLineCode())
        );
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.DUPLICATE_RESOURCE, "Production line code already exists");
        }
        MdProductionLine entity = new MdProductionLine();
        entity.setWorkshopId(request.getWorkshopId());
        entity.setLineCode(request.getLineCode());
        entity.setLineName(request.getLineName());
        entity.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : "ACTIVE");
        lineMapper.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ProductionLineSaveRequest request) {
        MdProductionLine entity = lineMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Production line not found");
        }
        if (!entity.getWorkshopId().equals(request.getWorkshopId())) {
            MdWorkshop workshop = workshopMapper.selectById(request.getWorkshopId());
            if (workshop == null) {
                throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Workshop not found");
            }
            entity.setWorkshopId(request.getWorkshopId());
        }
        entity.setLineName(request.getLineName());
        if (StringUtils.hasText(request.getStatus())) {
            entity.setStatus(request.getStatus());
        }
        lineMapper.updateById(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Long eqCount = equipmentMapper.selectCount(
                new LambdaQueryWrapper<MdEquipment>().eq(MdEquipment::getLineId, id)
        );
        if (eqCount != null && eqCount > 0) {
            throw new BizException(ErrorCode.CONFLICT, "Cannot delete production line with existing equipments");
        }
        lineMapper.deleteById(id);
    }
}
