package com.nexus.erp.sales.dto;

import com.nexus.erp.sales.entity.SalReturn;
import com.nexus.erp.sales.entity.SalReturnItem;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SalReturnDetailVO {

    private SalReturn salesReturn;
    private List<SalReturnItem> items;
}
