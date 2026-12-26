package com.nexus.erp.production.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProcessLogRequest {

    @NotBlank(message = "stageName is required")
    private String stageName;

    @DecimalMin(value = "0.0000", message = "outputQty must be >= 0")
    private BigDecimal outputQty = BigDecimal.ZERO;

    private String remark;
}
