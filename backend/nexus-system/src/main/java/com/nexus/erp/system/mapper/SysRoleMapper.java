package com.nexus.erp.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nexus.erp.system.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {

    @Select("""
            SELECT r.* FROM sys_role r
            INNER JOIN sys_user_role ur ON r.id = ur.role_id AND ur.tenant_id = r.tenant_id
            WHERE ur.user_id = #{userId} AND r.deleted = 0 AND r.status = 'ACTIVE'
            """)
    List<SysRole> selectActiveRolesByUserId(@Param("userId") Long userId);
}
