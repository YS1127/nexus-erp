package com.nexus.erp.sales.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.sales.dto.CustomerSaveRequest;
import com.nexus.erp.sales.entity.SalCustomer;
import com.nexus.erp.sales.mapper.SalCustomerMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SalCustomerService {

    private final SalCustomerMapper customerMapper;

    public PageResult<SalCustomer> page(PageQuery query, String region, String keyword, String status) {
        LambdaQueryWrapper<SalCustomer> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(region)) {
            wrapper.eq(SalCustomer::getRegion, region);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(SalCustomer::getCustomerCode, keyword)
                    .or().like(SalCustomer::getCustomerName, keyword)
                    .or().like(SalCustomer::getContactName, keyword));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(SalCustomer::getStatus, status);
        }
        wrapper.orderByDesc(SalCustomer::getId);
        return PageResult.of(customerMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public List<SalCustomer> options() {
        return customerMapper.selectList(
                new LambdaQueryWrapper<SalCustomer>()
                        .eq(SalCustomer::getStatus, "ACTIVE")
                        .orderByAsc(SalCustomer::getCustomerCode)
        );
    }

    public SalCustomer getRequired(Long id) {
        SalCustomer customer = customerMapper.selectById(id);
        if (customer == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Customer not found: " + id);
        }
        return customer;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CustomerSaveRequest request) {
        Long exists = customerMapper.selectCount(
                new LambdaQueryWrapper<SalCustomer>().eq(SalCustomer::getCustomerCode, request.getCustomerCode())
        );
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.DUPLICATE_RESOURCE, "Customer code already exists");
        }
        SalCustomer entity = new SalCustomer();
        entity.setCustomerCode(request.getCustomerCode());
        entity.setCustomerName(request.getCustomerName());
        entity.setRegion(request.getRegion());
        entity.setContactName(request.getContactName());
        entity.setPhone(request.getPhone());
        entity.setAddress(request.getAddress());
        entity.setCreditDays(request.getCreditDays() != null ? request.getCreditDays() : 30);
        entity.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : "ACTIVE");
        customerMapper.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, CustomerSaveRequest request) {
        SalCustomer entity = getRequired(id);
        entity.setCustomerName(request.getCustomerName());
        entity.setRegion(request.getRegion());
        entity.setContactName(request.getContactName());
        entity.setPhone(request.getPhone());
        entity.setAddress(request.getAddress());
        if (request.getCreditDays() != null) {
            entity.setCreditDays(request.getCreditDays());
        }
        if (StringUtils.hasText(request.getStatus())) {
            entity.setStatus(request.getStatus());
        }
        customerMapper.updateById(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        customerMapper.deleteById(id);
    }
}
