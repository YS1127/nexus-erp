package com.nexus.erp.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nexus.erp.system.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Set;

@Mapper
public interface SysPermissionMapper extends BaseMapper<SysPermission> {

    @Select("""
            SELECT DISTINCT p.perm_code FROM sys_permission p
            INNER JOIN sys_role_permission rp ON p.id = rp.permission_id
            INNER JOIN sys_user_role ur ON rp.role_id = ur.role_id AND rp.tenant_id = ur.tenant_id
            INNER JOIN sys_role r ON r.id = ur.role_id AND r.tenant_id = ur.tenant_id
            WHERE ur.tenant_id = #{tenantId} AND ur.user_id = #{userId}
              AND r.deleted = 0 AND r.status = 'ACTIVE'
            """)
    Set<String> selectPermCodesByUserId(@Param("tenantId") Long tenantId, @Param("userId") Long userId);
}
