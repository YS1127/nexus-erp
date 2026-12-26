package com.nexus.erp.procurement.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("pur_supplier")
public class PurSupplier extends BaseEntity {

    private String supplierCode;
    private String supplierName;
    private String contactName;
    private String phone;
    private String address;
    private Integer paymentTermsDays;
    private String status;
}
