
package com.nexus.erp.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nexus.erp.system.entity.SysUser;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {


    @Select("""
        SELECT id 
        FROM sys_user
        WHERE id = #{id} 
            AND deleted = 0
            AND status = 1
        FOR UPDATE
""")
    Long lockActiveUserById(@Param("id") Long id);
}
