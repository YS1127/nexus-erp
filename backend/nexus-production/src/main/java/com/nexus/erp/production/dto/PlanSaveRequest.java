package com.nexus.erp.production.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class PlanSaveRequest {

    private Long salesOrderId;
    private LocalDate startDate;
    private LocalDate dueDate;
    private String remark;

    @Valid
    @NotEmpty(message = "items must not be empty")
    private List<LineItem> items;

    @Data
    public static class LineItem {
        @NotNull(message = "productItemId is required")
        private Long productItemId;

        @NotNull(message = "planQty is required")
        @DecimalMin(value = "0.0001", message = "planQty must be > 0")
        private BigDecimal planQty;
    }
}
