package com.nexus.erp.procurement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class PurReceiptCreateRequest {

    @NotNull(message = "poId is required")
    private Long poId;

    private String remark;

    @Valid
    @NotEmpty(message = "items must not be empty")
    private List<LineItem> items;

    @Data
    public static class LineItem {
        @NotNull(message = "poItemId is required")
        private Long poItemId;

        @NotNull(message = "receiveQty is required")
        @DecimalMin(value = "0.0001", message = "receiveQty must be > 0")
        private BigDecimal receiveQty;
    }
}
