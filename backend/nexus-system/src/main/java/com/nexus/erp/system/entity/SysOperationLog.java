package com.nexus.erp.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_operation_log")
public class SysOperationLog {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long userId;
    private Long deptId;
    private String module;
    private String action;
    private String method;
    private String requestParams;
    private String status;
    private String errorMsg;
    private Long costMs;
    private String ip;
    private LocalDateTime createdAt;
}
