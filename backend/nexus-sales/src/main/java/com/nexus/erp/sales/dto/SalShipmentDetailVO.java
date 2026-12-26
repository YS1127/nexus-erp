package com.nexus.erp.sales.dto;

import com.nexus.erp.sales.entity.SalShipment;
import com.nexus.erp.sales.entity.SalShipmentItem;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalShipmentDetailVO {

    private SalShipment shipment;
    private List<SalShipmentItem> items;
}
