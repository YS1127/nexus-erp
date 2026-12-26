package com.nexus.erp.sales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sal_shipment")
public class SalShipment extends BaseEntity {

    private String shipmentNo;
    private Long soId;
    private Long customerId;
    private Long deptId;
    private Long ownerId;
    private String carrier;
    private String trackingNo;
    private BigDecimal totalAmount;
    private LocalDateTime shippedAt;
    private LocalDateTime signedAt;
    /** SHIPPED, SIGNED */
    private String status;
    private String remark;
}
