package com.nexus.erp.procurement.dto;

import com.nexus.erp.procurement.entity.PurOrder;
import com.nexus.erp.procurement.entity.PurOrderItem;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PurOrderDetailVO {

    private PurOrder order;
    private List<PurOrderItem> items;
}
