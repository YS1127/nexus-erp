package com.nexus.erp.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class StocktakeCreateRequest {

    private String remark;

    @Valid
    @NotEmpty(message = "items must not be empty")
    private List<LineItem> items;

    @Data
    public static class LineItem {
        @NotNull(message = "itemId is required")
        private Long itemId;

        @NotNull(message = "actualQty is required")
        @DecimalMin(value = "0.0000", message = "actualQty must be >= 0")
        private BigDecimal actualQty;
    }
}
