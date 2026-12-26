package com.nexus.erp.inventory.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class StockAdjustRequest {

    @NotNull(message = "itemId is required")
    private Long itemId;

    @NotNull(message = "qty is required")
    @DecimalMin(value = "0.0001", message = "qty must be > 0")
    private BigDecimal qty;

    private BigDecimal unitCost;
    private String remark;
}
