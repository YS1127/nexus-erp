package com.nexus.erp.production.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("prod_process_log")
public class ProdProcessLog {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long tenantId;
    private Long woId;
    private String stageName;
    private Long operatorId;
    private BigDecimal outputQty;
    private String remark;
    private LocalDateTime loggedAt;
    private LocalDateTime createdAt;
}
