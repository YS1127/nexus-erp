package com.nexus.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.system.entity.SysOperationLog;
import com.nexus.erp.system.mapper.SysOperationLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class SysOperationLogService {

    private final SysOperationLogMapper operationLogMapper;

    public PageResult<SysOperationLog> page(PageQuery query, String module, String status) {
        LambdaQueryWrapper<SysOperationLog> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(module)) {
            wrapper.eq(SysOperationLog::getModule, module);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(SysOperationLog::getStatus, status);
        }
        wrapper.orderByDesc(SysOperationLog::getId);

        Page<SysOperationLog> page = operationLogMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper
        );
        return PageResult.of(page);
    }
}
