package com.nexus.erp.production.dto;

import com.nexus.erp.production.entity.ProdPlan;
import com.nexus.erp.production.entity.ProdPlanItem;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlanDetailVO {

    private ProdPlan plan;
    private List<ProdPlanItem> items;
}
