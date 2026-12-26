package com.nexus.erp.sales.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class SalOrderSaveRequest {

    @NotNull(message = "customerId is required")
    private Long customerId;

    private LocalDate orderDate;
    private LocalDate dueDate;
    private String remark;

    @Valid
    @NotEmpty(message = "items must not be empty")
    private List<LineItem> items;

    @Data
    public static class LineItem {
        @NotNull(message = "itemId is required")
        private Long itemId;

        @NotNull(message = "orderQty is required")
        @DecimalMin(value = "0.0001", message = "orderQty must be > 0")
        private BigDecimal orderQty;

        @NotNull(message = "unitPrice is required")
        @DecimalMin(value = "0.0000", message = "unitPrice must be >= 0")
        private BigDecimal unitPrice;
    }
}
