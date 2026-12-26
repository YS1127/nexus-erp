package com.nexus.erp.inventory.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("inv_stocktake")
public class InvStocktake extends BaseEntity {

    private String stocktakeNo;
    private Long deptId;
    private Long ownerId;
    /** DRAFT, PENDING_APPROVAL, APPROVED, REJECTED */
    private String status;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private String remark;
}
