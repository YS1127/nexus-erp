package com.nexus.erp.procurement.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.procurement.dto.SupplierSaveRequest;
import com.nexus.erp.procurement.entity.PurSupplier;
import com.nexus.erp.procurement.mapper.PurSupplierMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PurSupplierService {

    private final PurSupplierMapper supplierMapper;

    public PageResult<PurSupplier> page(PageQuery query, String keyword, String status) {
        LambdaQueryWrapper<PurSupplier> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(PurSupplier::getSupplierCode, keyword)
                    .or().like(PurSupplier::getSupplierName, keyword)
                    .or().like(PurSupplier::getContactName, keyword));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(PurSupplier::getStatus, status);
        }
        wrapper.orderByDesc(PurSupplier::getId);
        return PageResult.of(supplierMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public List<PurSupplier> options() {
        return supplierMapper.selectList(
                new LambdaQueryWrapper<PurSupplier>()
                        .eq(PurSupplier::getStatus, "ACTIVE")
                        .orderByAsc(PurSupplier::getSupplierCode)
        );
    }

    public PurSupplier getRequired(Long id) {
        PurSupplier supplier = supplierMapper.selectById(id);
        if (supplier == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Supplier not found: " + id);
        }
        return supplier;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(SupplierSaveRequest request) {
        Long exists = supplierMapper.selectCount(
                new LambdaQueryWrapper<PurSupplier>().eq(PurSupplier::getSupplierCode, request.getSupplierCode())
        );
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.DUPLICATE_RESOURCE, "Supplier code already exists");
        }
        PurSupplier entity = new PurSupplier();
        entity.setSupplierCode(request.getSupplierCode());
        entity.setSupplierName(request.getSupplierName());
        entity.setContactName(request.getContactName());
        entity.setPhone(request.getPhone());
        entity.setAddress(request.getAddress());
        entity.setPaymentTermsDays(request.getPaymentTermsDays() != null ? request.getPaymentTermsDays() : 30);
        entity.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : "ACTIVE");
        supplierMapper.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SupplierSaveRequest request) {
        PurSupplier entity = getRequired(id);
        entity.setSupplierName(request.getSupplierName());
        entity.setContactName(request.getContactName());
        entity.setPhone(request.getPhone());
        entity.setAddress(request.getAddress());
        if (request.getPaymentTermsDays() != null) {
            entity.setPaymentTermsDays(request.getPaymentTermsDays());
        }
        if (StringUtils.hasText(request.getStatus())) {
            entity.setStatus(request.getStatus());
        }
        supplierMapper.updateById(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        supplierMapper.deleteById(id);
    }
}
