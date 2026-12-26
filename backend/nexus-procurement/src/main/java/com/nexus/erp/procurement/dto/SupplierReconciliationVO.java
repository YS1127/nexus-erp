package com.nexus.erp.procurement.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class SupplierReconciliationVO {

    private Long supplierId;
    private String supplierCode;
    private String supplierName;
    private long orderCount;
    private BigDecimal totalOrderAmount;
    private long receiptCount;
    private BigDecimal totalReceivedAmount;
    private BigDecimal pendingReceiveAmount;
}
