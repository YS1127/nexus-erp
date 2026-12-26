package com.nexus.erp.finance.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class PaymentWriteOffRequest {

    @NotNull(message = "refId is required")
    private Long refId;

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be > 0")
    private BigDecimal amount;

    /** BANK_TRANSFER, ALIPAY, WECHAT, CASH */
    private String paymentMethod = "BANK_TRANSFER";

    private LocalDateTime paidAt;
    private String remark;
}
