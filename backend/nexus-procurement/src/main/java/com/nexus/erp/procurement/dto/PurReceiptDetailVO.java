package com.nexus.erp.procurement.dto;

import com.nexus.erp.procurement.entity.PurReceipt;
import com.nexus.erp.procurement.entity.PurReceiptItem;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PurReceiptDetailVO {

    private PurReceipt receipt;
    private List<PurReceiptItem> items;
}
