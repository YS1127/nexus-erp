package com.nexus.erp.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.context.UserContext;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.common.id.SegmentIdGenerator;
import com.nexus.erp.common.redis.DistributedLockService;
import com.nexus.erp.common.redis.RedisKeyBuilder;
import com.nexus.erp.inventory.dto.StockBalanceVO;
import com.nexus.erp.inventory.entity.InvItem;
import com.nexus.erp.inventory.entity.InvStock;
import com.nexus.erp.inventory.entity.InvStockTxn;
import com.nexus.erp.inventory.facade.InventoryFacade;
import com.nexus.erp.inventory.mapper.InvItemMapper;
import com.nexus.erp.inventory.mapper.InvStockMapper;
import com.nexus.erp.inventory.mapper.InvStockTxnMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InvStockService implements InventoryFacade {

    private final InvItemMapper itemMapper;
    private final InvStockMapper stockMapper;
    private final InvStockTxnMapper txnMapper;
    private final SegmentIdGenerator idGenerator;
    private final ObjectProvider<DistributedLockService> lockServiceProvider;

    @Override
    public InvItem getItemRequired(Long itemId) {
        InvItem item = itemMapper.selectById(itemId);
        if (item == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Item not found: " + itemId);
        }
        return item;
    }

    @Override
    public InvStock getStockRequired(Long itemId) {
        InvStock stock = stockMapper.selectOne(new LambdaQueryWrapper<InvStock>().eq(InvStock::getItemId, itemId));
        if (stock == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Stock record not found for itemId: " + itemId);
        }
        return stock;
    }

    @Override
    public BigDecimal getAvailableQty(Long itemId) {
        InvStock stock = stockMapper.selectOne(new LambdaQueryWrapper<InvStock>().eq(InvStock::getItemId, itemId));
        return stock != null ? stock.getAvailableQty() : BigDecimal.ZERO;
    }

    public PageResult<StockBalanceVO> pageStocks(PageQuery query, String itemType, String keyword, Boolean onlyBelowSafety) {
        LambdaQueryWrapper<InvItem> itemWrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(itemType)) {
            itemWrapper.eq(InvItem::getItemType, itemType);
        }
        if (StringUtils.hasText(keyword)) {
            itemWrapper.and(w -> w.like(InvItem::getItemCode, keyword).or().like(InvItem::getItemName, keyword));
        }
        itemWrapper.orderByDesc(InvItem::getId);

        if (Boolean.TRUE.equals(onlyBelowSafety)) {
            List<StockBalanceVO> alerts = listAlerts(itemType, keyword);
            int from = (int) Math.min((query.getPageNum() - 1) * query.getPageSize(), alerts.size());
            int to = (int) Math.min(from + query.getPageSize(), alerts.size());
            return PageResult.of(alerts.subList(from, to), alerts.size(), query.getPageNum(), query.getPageSize());
        }

        Page<InvItem> itemPage = itemMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), itemWrapper);
        List<StockBalanceVO> records = assembleBalances(itemPage.getRecords());
        return PageResult.of(records, itemPage.getTotal(), itemPage.getCurrent(), itemPage.getSize());
    }

    public List<StockBalanceVO> listAlerts(String itemType, String keyword) {
        LambdaQueryWrapper<InvItem> wrapper = new LambdaQueryWrapper<InvItem>()
                .gt(InvItem::getSafetyStock, BigDecimal.ZERO)
                .eq(InvItem::getStatus, "ACTIVE");
        if (StringUtils.hasText(itemType)) {
            wrapper.eq(InvItem::getItemType, itemType);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(InvItem::getItemCode, keyword).or().like(InvItem::getItemName, keyword));
        }
        List<InvItem> items = itemMapper.selectList(wrapper);
        return assembleBalances(items).stream()
                .filter(StockBalanceVO::isBelowSafety)
                .toList();
    }

    public PageResult<InvStockTxn> pageTxns(PageQuery query, Long itemId, String txnType, String refNo) {
        LambdaQueryWrapper<InvStockTxn> wrapper = new LambdaQueryWrapper<>();
        if (itemId != null) {
            wrapper.eq(InvStockTxn::getItemId, itemId);
        }
        if (StringUtils.hasText(txnType)) {
            wrapper.eq(InvStockTxn::getTxnType, txnType);
        }
        if (StringUtils.hasText(refNo)) {
            wrapper.like(InvStockTxn::getRefNo, refNo);
        }
        wrapper.orderByDesc(InvStockTxn::getId);
        return PageResult.of(txnMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void inbound(Long itemId, BigDecimal qty, String txnType, BigDecimal unitCostSnapshot,
                        String refType, Long refId, String refNo, String remark) {
        validatePositiveQty(qty);
        runWithItemLock(itemId, () -> {
            InvItem item = getItemRequired(itemId);
            ensureStockExists(itemId);

            int updated = stockMapper.increaseAvailable(itemId, qty);
            if (updated == 0) {
                throw new BizException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT, "Failed to increase stock");
            }
            InvStock after = getStockRequired(itemId);
            BigDecimal cost = unitCostSnapshot != null ? unitCostSnapshot : item.getStandardCost();
            recordTxn(itemId, txnType, qty, after.getTotalQty().subtract(qty), after.getTotalQty(),
                    cost, refType, refId, refNo, remark);
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void outboundAvailable(Long itemId, BigDecimal qty, String txnType,
                                  String refType, Long refId, String refNo, String remark) {
        validatePositiveQty(qty);
        runWithItemLock(itemId, () -> {
            InvItem item = getItemRequired(itemId);
            int updated = stockMapper.decreaseAvailable(itemId, qty);
            if (updated == 0) {
                throw new BizException(ErrorCode.INSUFFICIENT_STOCK,
                        "Insufficient available stock for item: " + item.getItemCode());
            }
            InvStock after = getStockRequired(itemId);
            BigDecimal delta = qty.negate();
            recordTxn(itemId, txnType, delta, after.getTotalQty().add(qty), after.getTotalQty(),
                    item.getStandardCost(), refType, refId, refNo, remark);
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void lockStock(Long itemId, BigDecimal qty, String refType, Long refId, String refNo) {
        validatePositiveQty(qty);
        runWithItemLock(itemId, () -> {
            InvItem item = getItemRequired(itemId);
            int updated = stockMapper.lockAvailable(itemId, qty);
            if (updated == 0) {
                throw new BizException(ErrorCode.INSUFFICIENT_STOCK,
                        "Insufficient available stock to lock for item: " + item.getItemCode());
            }
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unlockStock(Long itemId, BigDecimal qty, String refType, Long refId, String refNo) {
        validatePositiveQty(qty);
        runWithItemLock(itemId, () -> {
            InvItem item = getItemRequired(itemId);
            int updated = stockMapper.unlockLocked(itemId, qty);
            if (updated == 0) {
                throw new BizException(ErrorCode.CONFLICT,
                        "Insufficient locked stock to release for item: " + item.getItemCode());
            }
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deductLockedStock(Long itemId, BigDecimal qty, String txnType,
                                  String refType, Long refId, String refNo, String remark) {
        validatePositiveQty(qty);
        runWithItemLock(itemId, () -> {
            InvItem item = getItemRequired(itemId);
            int updated = stockMapper.deductLocked(itemId, qty);
            if (updated == 0) {
                throw new BizException(ErrorCode.INSUFFICIENT_STOCK,
                        "Insufficient locked stock to deduct for item: " + item.getItemCode());
            }
            InvStock after = getStockRequired(itemId);
            recordTxn(itemId, txnType, qty.negate(), after.getTotalQty().add(qty), after.getTotalQty(),
                    item.getStandardCost(), refType, refId, refNo, remark);
        });
    }

    private void runWithItemLock(Long itemId, Runnable action) {
        DistributedLockService lockService = lockServiceProvider.getIfAvailable();
        if (lockService != null) {
            String key = RedisKeyBuilder.build("inv", "lock:stock", String.valueOf(itemId));
            lockService.executeWithLock(key, 5, 10, TimeUnit.SECONDS, action);
        } else {
            action.run();
        }
    }

    private void ensureStockExists(Long itemId) {
        InvStock existing = stockMapper.selectOne(new LambdaQueryWrapper<InvStock>().eq(InvStock::getItemId, itemId));
        if (existing == null) {
            InvStock stock = new InvStock();
            stock.setItemId(itemId);
            stock.setTotalQty(BigDecimal.ZERO);
            stock.setLockedQty(BigDecimal.ZERO);
            stock.setAvailableQty(BigDecimal.ZERO);
            stock.setVersion(0);
            stockMapper.insert(stock);
        }
    }

    private void recordTxn(Long itemId, String txnType, BigDecimal qtyDelta,
                           BigDecimal beforeQty, BigDecimal afterQty, BigDecimal unitCost,
                           String refType, Long refId, String refNo, String remark) {
        InvStockTxn txn = new InvStockTxn();
        txn.setTxnNo(idGenerator.nextCode("txn_no", "TXN"));
        txn.setItemId(itemId);
        txn.setTxnType(txnType);
        txn.setQtyDelta(qtyDelta);
        txn.setBeforeQty(beforeQty);
        txn.setAfterQty(afterQty);
        txn.setUnitCostSnapshot(unitCost != null ? unitCost : BigDecimal.ZERO);
        txn.setRefType(refType);
        txn.setRefId(refId);
        txn.setRefNo(refNo);
        txn.setRemark(remark);
        txn.setCreatedBy(UserContext.getUserId());
        txn.setCreatedAt(LocalDateTime.now());
        txnMapper.insert(txn);
    }

    private void validatePositiveQty(BigDecimal qty) {
        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "Quantity must be greater than zero");
        }
    }

    private List<StockBalanceVO> assembleBalances(List<InvItem> items) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> itemIds = items.stream().map(InvItem::getId).toList();
        Map<Long, InvStock> stockMap = stockMapper.selectList(
                        new LambdaQueryWrapper<InvStock>().in(InvStock::getItemId, itemIds)
                ).stream()
                .collect(Collectors.toMap(InvStock::getItemId, Function.identity(), (a, b) -> a));

        return items.stream().map(item -> {
            InvStock stock = stockMap.get(item.getId());
            BigDecimal total = stock != null ? stock.getTotalQty() : BigDecimal.ZERO;
            BigDecimal locked = stock != null ? stock.getLockedQty() : BigDecimal.ZERO;
            BigDecimal available = stock != null ? stock.getAvailableQty() : BigDecimal.ZERO;
            boolean belowSafety = item.getSafetyStock() != null
                    && item.getSafetyStock().compareTo(BigDecimal.ZERO) > 0
                    && available.compareTo(item.getSafetyStock()) < 0;

            StockBalanceVO vo = new StockBalanceVO();
            vo.setItemId(item.getId());
            vo.setItemCode(item.getItemCode());
            vo.setItemName(item.getItemName());
            vo.setItemType(item.getItemType());
            vo.setCategory(item.getCategory());
            vo.setUnit(item.getUnit());
            vo.setStandardCost(item.getStandardCost());
            vo.setSafetyStock(item.getSafetyStock());
            vo.setTotalQty(total);
            vo.setLockedQty(locked);
            vo.setAvailableQty(available);
            vo.setBelowSafety(belowSafety);
            return vo;
        }).toList();
    }
}
