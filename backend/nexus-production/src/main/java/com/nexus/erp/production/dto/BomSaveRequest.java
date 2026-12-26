package com.nexus.erp.production.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class BomSaveRequest {

    @NotBlank(message = "bomCode is required")
    private String bomCode;

    @NotNull(message = "productItemId is required")
    private Long productItemId;

    private String versionNo = "V1.0";
    private Boolean isDefault = true;
    private String status = "ACTIVE";
    private String remark;

    @Valid
    @NotEmpty(message = "items must not be empty")
    private List<LineItem> items;

    @Data
    public static class LineItem {
        @NotNull(message = "materialItemId is required")
        private Long materialItemId;

        @NotNull(message = "qtyPerUnit is required")
        @DecimalMin(value = "0.0001", message = "qtyPerUnit must be > 0")
        private BigDecimal qtyPerUnit;

        @DecimalMin(value = "0.0000", message = "scrapRate must be >= 0")
        private BigDecimal scrapRate = BigDecimal.ZERO;

        private Integer sortOrder = 0;
    }
}
