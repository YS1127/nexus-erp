package com.nexus.erp.system.service;

import com.nexus.erp.system.dto.CreateRoleRequest;
import com.nexus.erp.system.entity.SysRole;
import java.util.List;

public interface SysRoleService {
    Long createRole(CreateRoleRequest request);
    SysRole getRoleById(Long roleId);
    List<SysRole> listRoles();
    void assignPermissions(Long roleId, List<Long> permissionIds);
}
