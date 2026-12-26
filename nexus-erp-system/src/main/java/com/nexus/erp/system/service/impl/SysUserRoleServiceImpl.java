package com.nexus.erp.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nexus.erp.common.exception.BusinessException;
import com.nexus.erp.common.result.ResultCode;
import com.nexus.erp.system.entity.SysRole;
import com.nexus.erp.system.entity.SysUserRole;
import com.nexus.erp.system.mapper.SysRoleMapper;
import com.nexus.erp.system.mapper.SysUserMapper;
import com.nexus.erp.system.mapper.SysUserRoleMapper;
import com.nexus.erp.system.service.SysUserRoleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class SysUserRoleServiceImpl implements SysUserRoleService {

    private final SysUserMapper sysUserMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysUserRoleMapper sysUserRoleMapper;

    public SysUserRoleServiceImpl(SysUserMapper sysUserMapper, SysRoleMapper sysRoleMapper, SysUserRoleMapper sysUserRoleMapper) {
        this.sysUserMapper = sysUserMapper;
        this.sysRoleMapper = sysRoleMapper;
        this.sysUserRoleMapper = sysUserRoleMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long userId, List<Long> roleIds) {
        // 1. 校验参数
        if (userId == null || userId <= 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "用户id非法");
        }
        if (roleIds == null) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "角色ID集合不能为空"
            );
        }
        Set<Long> uniqueIds = new HashSet<>(roleIds);

        // 2. 锁定用户记录
        Long lockedUserId = this.sysUserMapper.lockActiveUserById(userId);
        if (lockedUserId == null) {
            throw new BusinessException(
                    ResultCode.NOT_FOUND,
                    "用户不存在或已禁用"
            );
        }
        // 3. 校验角色是否全部存在且启用
        List<SysRole> roles = this.sysRoleMapper.selectBatchIds(uniqueIds);
        // 4. 删除旧的用户角色关联
        LambdaQueryWrapper<SysUserRole> wrapper =
                Wrappers.lambdaQuery(SysUserRole.class)
                        .eq(SysUserRole::getUserId, userId);

        this.sysUserRoleMapper.delete(wrapper);
        // 5. 插入新的用户角色关联
        for (Long roleId : uniqueIds) {
            SysUserRole userRole = null;
            userRole = new SysUserRole();
            userRole.setUserId(userId);
            userRole.setRoleId(roleId);
            this.sysUserRoleMapper.insert(userRole);
        }

    }

    @Override
    public List<String> getEffectivePermissionCodes(Long userId) {
        // TODO: 查询关联表并返回角色ID
        return List.of();
    }

    @Override
    public List<Long> getRoleIdsByUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "用户id非法");
        }

        LambdaQueryWrapper<SysUserRole> wrapper =
                Wrappers.lambdaQuery(SysUserRole.class)
                        .select(SysUserRole::getRoleId)
                        .eq(SysUserRole::getUserId, userId)
                        .orderByAsc(SysUserRole::getRoleId);

        List<SysUserRole> sysUserRoles = this.sysUserRoleMapper.selectList(wrapper);
        return sysUserRoles.stream()
                .map(SysUserRole::getRoleId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }


    public static void main(String[] args) {
        int i = 1;
        int j = i++;
        Map<String, Integer> map = new HashMap<>();
        map.put(null,1);
        map.put("s", null);
        map.put(null, null);
        map.put("a", 23);
        String s = "1";
        System.out.println(j);
    }
}
