package com.nexus.erp.procurement.facade;

import java.math.BigDecimal;
import java.util.List;

/**
 * Cross-module Facade exposed by nexus-procurement (e.g. for MRP auto-drafting purchase orders).
 */
public interface ProcurementFacade {

    record MrpOrderLine(Long itemId, BigDecimal orderQty, BigDecimal unitPrice) {
    }

    Long createMrpDraftOrder(Long supplierId, Long sourcePlanId, List<MrpOrderLine> items, String remark);
}
