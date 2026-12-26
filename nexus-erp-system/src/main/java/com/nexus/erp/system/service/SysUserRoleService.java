package com.nexus.erp.system.service;

import java.util.List;

public interface SysUserRoleService {
    void assignRoles(Long userId, List<Long> roleIds);
    List<String> getEffectivePermissionCodes(Long userId);

    List<Long> getRoleIdsByUserId(Long id);
}
