package com.nexus.erp.sales.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class SalReturnCreateRequest {

    @NotNull(message = "soId is required")
    private Long soId;

    private String reason;

    @Valid
    @NotEmpty(message = "items must not be empty")
    private List<LineItem> items;

    @Data
    public static class LineItem {
        @NotNull(message = "soItemId is required")
        private Long soItemId;

        @NotNull(message = "returnQty is required")
        @DecimalMin(value = "0.0001", message = "returnQty must be > 0")
        private BigDecimal returnQty;
    }
}
