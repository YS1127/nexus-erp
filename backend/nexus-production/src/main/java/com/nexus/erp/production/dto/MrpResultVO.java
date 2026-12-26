package com.nexus.erp.production.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MrpResultVO {

    private Long planId;
    private List<Long> workOrderIds;
    private List<Long> purchaseOrderIds;
    private Map<Long, BigDecimal> rawMaterialShortages;
}
