package com.nexus.erp.production.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class QcInspectRequest {

    @NotNull(message = "inspectedQty is required")
    @DecimalMin(value = "0.0001", message = "inspectedQty must be > 0")
    private BigDecimal inspectedQty;

    @NotNull(message = "qualifiedQty is required")
    @DecimalMin(value = "0.0000", message = "qualifiedQty must be >= 0")
    private BigDecimal qualifiedQty;

    @NotNull(message = "scrapQty is required")
    @DecimalMin(value = "0.0000", message = "scrapQty must be >= 0")
    private BigDecimal scrapQty;

    private String defectReason;
}
