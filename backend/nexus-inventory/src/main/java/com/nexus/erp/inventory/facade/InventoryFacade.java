package com.nexus.erp.inventory.facade;

import com.nexus.erp.inventory.entity.InvItem;
import com.nexus.erp.inventory.entity.InvStock;

import java.math.BigDecimal;

/**
 * Cross-module Facade exposed by nexus-inventory to procurement, production, and sales.
 * Other modules must invoke this interface rather than accessing inventory mappers directly.
 */
public interface InventoryFacade {

    InvItem getItemRequired(Long itemId);

    InvStock getStockRequired(Long itemId);

    BigDecimal getAvailableQty(Long itemId);

    void inbound(Long itemId, BigDecimal qty, String txnType, BigDecimal unitCostSnapshot,
                 String refType, Long refId, String refNo, String remark);

    void outboundAvailable(Long itemId, BigDecimal qty, String txnType,
                           String refType, Long refId, String refNo, String remark);

    void lockStock(Long itemId, BigDecimal qty, String refType, Long refId, String refNo);

    void unlockStock(Long itemId, BigDecimal qty, String refType, Long refId, String refNo);

    void deductLockedStock(Long itemId, BigDecimal qty, String txnType,
                           String refType, Long refId, String refNo, String remark);
}
