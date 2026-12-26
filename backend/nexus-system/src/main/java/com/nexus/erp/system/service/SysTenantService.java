package com.nexus.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.system.dto.TenantSaveRequest;
import com.nexus.erp.system.entity.SysTenant;
import com.nexus.erp.system.mapper.SysTenantMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class SysTenantService {

    private final SysTenantMapper tenantMapper;

    public PageResult<SysTenant> page(PageQuery query, String keyword, String status) {
        LambdaQueryWrapper<SysTenant> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(SysTenant::getTenantCode, keyword).or().like(SysTenant::getTenantName, keyword));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(SysTenant::getStatus, status);
        }
        wrapper.orderByAsc(SysTenant::getId);
        Page<SysTenant> page = tenantMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(TenantSaveRequest request) {
        Long exists = tenantMapper.selectCount(
                new LambdaQueryWrapper<SysTenant>().eq(SysTenant::getTenantCode, request.getTenantCode())
        );
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.DUPLICATE_RESOURCE, "Tenant code already exists");
        }
        SysTenant tenant = new SysTenant();
        tenant.setTenantCode(request.getTenantCode());
        tenant.setTenantName(request.getTenantName());
        tenant.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : "ACTIVE");
        tenant.setExpiredAt(request.getExpiredAt());
        tenantMapper.insert(tenant);
        return tenant.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, TenantSaveRequest request) {
        SysTenant tenant = tenantMapper.selectById(id);
        if (tenant == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Tenant not found");
        }
        tenant.setTenantName(request.getTenantName());
        if (StringUtils.hasText(request.getStatus())) {
            tenant.setStatus(request.getStatus());
        }
        tenant.setExpiredAt(request.getExpiredAt());
        tenantMapper.updateById(tenant);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        tenantMapper.deleteById(id);
    }
}
