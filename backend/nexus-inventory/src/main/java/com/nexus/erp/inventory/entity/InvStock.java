package com.nexus.erp.inventory.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("inv_stock")
public class InvStock extends BaseEntity {

    private Long itemId;
    private BigDecimal totalQty;
    private BigDecimal lockedQty;
    private BigDecimal availableQty;

    @Version
    private Integer version;
}
