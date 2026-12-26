package com.nexus.erp.sales.facade;

/**
 * Cross-module Facade exposed by nexus-sales (e.g. for nexus-finance to mark an order COMPLETED when fully paid).
 */
public interface SalesFacade {

    void markOrderCompletedIfShipped(Long soId);
}
