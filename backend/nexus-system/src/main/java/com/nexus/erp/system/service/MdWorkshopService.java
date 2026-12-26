package com.nexus.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.system.dto.WorkshopSaveRequest;
import com.nexus.erp.system.entity.MdProductionLine;
import com.nexus.erp.system.entity.MdWorkshop;
import com.nexus.erp.system.mapper.MdProductionLineMapper;
import com.nexus.erp.system.mapper.MdWorkshopMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MdWorkshopService {

    private final MdWorkshopMapper workshopMapper;
    private final MdProductionLineMapper lineMapper;

    public PageResult<MdWorkshop> page(PageQuery query, String keyword, String status) {
        LambdaQueryWrapper<MdWorkshop> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(MdWorkshop::getWorkshopCode, keyword)
                    .or().like(MdWorkshop::getWorkshopName, keyword));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(MdWorkshop::getStatus, status);
        }
        wrapper.orderByDesc(MdWorkshop::getId);
        return PageResult.of(workshopMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public List<MdWorkshop> listActive() {
        return workshopMapper.selectList(
                new LambdaQueryWrapper<MdWorkshop>()
                        .eq(MdWorkshop::getStatus, "ACTIVE")
                        .orderByAsc(MdWorkshop::getWorkshopCode)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(WorkshopSaveRequest request) {
        Long exists = workshopMapper.selectCount(
                new LambdaQueryWrapper<MdWorkshop>().eq(MdWorkshop::getWorkshopCode, request.getWorkshopCode())
        );
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.DUPLICATE_RESOURCE, "Workshop code already exists");
        }
        MdWorkshop entity = new MdWorkshop();
        entity.setWorkshopCode(request.getWorkshopCode());
        entity.setWorkshopName(request.getWorkshopName());
        entity.setManagerId(request.getManagerId());
        entity.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : "ACTIVE");
        workshopMapper.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, WorkshopSaveRequest request) {
        MdWorkshop entity = workshopMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Workshop not found");
        }
        entity.setWorkshopName(request.getWorkshopName());
        entity.setManagerId(request.getManagerId());
        if (StringUtils.hasText(request.getStatus())) {
            entity.setStatus(request.getStatus());
        }
        workshopMapper.updateById(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Long lineCount = lineMapper.selectCount(
                new LambdaQueryWrapper<MdProductionLine>().eq(MdProductionLine::getWorkshopId, id)
        );
        if (lineCount != null && lineCount > 0) {
            throw new BizException(ErrorCode.CONFLICT, "Cannot delete workshop with existing production lines");
        }
        workshopMapper.deleteById(id);
    }
}
