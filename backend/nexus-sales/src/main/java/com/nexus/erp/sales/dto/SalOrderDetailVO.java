package com.nexus.erp.sales.dto;

import com.nexus.erp.sales.entity.SalOrder;
import com.nexus.erp.sales.entity.SalOrderItem;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalOrderDetailVO {

    private SalOrder order;
    private List<SalOrderItem> items;
}
