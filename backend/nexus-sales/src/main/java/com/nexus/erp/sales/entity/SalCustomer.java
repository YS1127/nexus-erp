package com.nexus.erp.sales.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sal_customer")
public class SalCustomer extends BaseEntity {

    private String customerCode;
    private String customerName;
    private String region;
    private String contactName;
    private String phone;
    private String address;
    private Integer creditDays;
    private String status;
}
