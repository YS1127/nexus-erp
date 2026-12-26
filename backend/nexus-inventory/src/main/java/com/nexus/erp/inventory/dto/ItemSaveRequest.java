package com.nexus.erp.inventory.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ItemSaveRequest {

    @NotBlank(message = "itemCode is required")
    private String itemCode;

    @NotBlank(message = "itemName is required")
    private String itemName;

    /** RAW_MATERIAL, SEMI_FINISHED, FINISHED */
    @NotBlank(message = "itemType is required")
    private String itemType;

    private String category;
    private String unit = "PCS";
    private String spec;

    @DecimalMin(value = "0.0000", message = "standardCost must be >= 0")
    private BigDecimal standardCost = BigDecimal.ZERO;

    @DecimalMin(value = "0.0000", message = "salePrice must be >= 0")
    private BigDecimal salePrice = BigDecimal.ZERO;

    @DecimalMin(value = "0.0000", message = "safetyStock must be >= 0")
    private BigDecimal safetyStock = BigDecimal.ZERO;

    private Long defaultSupplierId;
    private String status = "ACTIVE";
}
