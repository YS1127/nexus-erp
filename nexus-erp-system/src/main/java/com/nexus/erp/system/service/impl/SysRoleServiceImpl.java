package com.nexus.erp.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nexus.erp.common.exception.BusinessException;
import com.nexus.erp.common.result.ResultCode;
import com.nexus.erp.system.dto.CreateRoleRequest;
import com.nexus.erp.system.entity.SysRole;
import com.nexus.erp.system.mapper.SysRoleMapper;
import com.nexus.erp.system.service.SysRoleService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import java.util.List;

/** Fill in the role business logic, including the permission assignment transaction. */
@Service
public class SysRoleServiceImpl implements SysRoleService {


    private final SysRoleMapper sysRoleMapper;

    public SysRoleServiceImpl(SysRoleMapper sysRoleMapper) {
        this.sysRoleMapper = sysRoleMapper;
    }

    @Override
    public Long createRole(CreateRoleRequest request) {
        LambdaQueryWrapper<SysRole> wrapper = Wrappers.<SysRole>lambdaQuery()
                .eq(SysRole::getRoleCode, request.roleCode());
        SysRole sysRole = this.sysRoleMapper.selectOne(wrapper);
        if (sysRole != null) {
            throw new BusinessException(ResultCode.CONFLICT, "角色编码已经存在");
        }
        SysRole insertRole = new SysRole();
        BeanUtils.copyProperties(request, insertRole);
        this.sysRoleMapper.insert(insertRole);
        return insertRole.getId();
    }

    @Override
    public SysRole getRoleById(Long roleId) {
        return this.sysRoleMapper.selectById(roleId);
    }

    @Override
    public List<SysRole> listRoles() {
        return this.sysRoleMapper.selectList(null);
    }

    @Override
    public void assignPermissions(Long roleId, List<Long> permissionIds) {
        // Add @Transactional when implementing replacement of the role's permissions.
        throw new UnsupportedOperationException("Implement assignPermissions");
    }
}
