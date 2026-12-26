package com.nexus.erp.inventory.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("inv_item")
public class InvItem extends BaseEntity {

    private String itemCode;
    private String itemName;
    /** RAW_MATERIAL, SEMI_FINISHED, FINISHED */
    private String itemType;
    private String category;
    private String unit;
    private String spec;
    private BigDecimal standardCost;
    private BigDecimal salePrice;
    private BigDecimal safetyStock;
    private Long defaultSupplierId;
    private String status;
}
