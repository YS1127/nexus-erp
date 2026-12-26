package com.nexus.erp.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nexus.erp.system.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface SysPermissionMapper extends BaseMapper<SysPermission> {
    // DISTINCT removes permissions granted by more than one enabled role.
    @Select("""
            SELECT DISTINCT p.permission_code
            FROM sys_user u
            JOIN sys_user_role ur ON ur.user_id = u.id
            JOIN sys_role r ON r.id = ur.role_id
            JOIN sys_role_permission rp ON rp.role_id = r.id
            JOIN sys_permission p ON p.id = rp.permission_id
            WHERE u.id = #{userId}
              AND u.deleted = 0 AND u.status = 1 AND r.status = 1
            ORDER BY p.permission_code
            """)
    List<String> selectEffectivePermissionCodes(@Param("userId") Long userId);
}
