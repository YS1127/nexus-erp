package com.nexus.erp.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.inventory.dto.ItemSaveRequest;
import com.nexus.erp.inventory.entity.InvItem;
import com.nexus.erp.inventory.entity.InvStock;
import com.nexus.erp.inventory.mapper.InvItemMapper;
import com.nexus.erp.inventory.mapper.InvStockMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class InvItemService {

    private static final Set<String> VALID_ITEM_TYPES = Set.of("RAW_MATERIAL", "SEMI_FINISHED", "FINISHED");

    private final InvItemMapper itemMapper;
    private final InvStockMapper stockMapper;

    public PageResult<InvItem> page(PageQuery query, String itemType, String keyword, String status) {
        LambdaQueryWrapper<InvItem> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(itemType)) {
            wrapper.eq(InvItem::getItemType, itemType);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(InvItem::getItemCode, keyword)
                    .or().like(InvItem::getItemName, keyword)
                    .or().like(InvItem::getSpec, keyword));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(InvItem::getStatus, status);
        }
        wrapper.orderByDesc(InvItem::getId);
        return PageResult.of(itemMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public List<InvItem> options(String itemType) {
        LambdaQueryWrapper<InvItem> wrapper = new LambdaQueryWrapper<InvItem>()
                .eq(InvItem::getStatus, "ACTIVE");
        if (StringUtils.hasText(itemType)) {
            wrapper.eq(InvItem::getItemType, itemType);
        }
        wrapper.orderByAsc(InvItem::getItemCode);
        return itemMapper.selectList(wrapper);
    }

    public InvItem getRequired(Long id) {
        InvItem item = itemMapper.selectById(id);
        if (item == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Item not found: " + id);
        }
        return item;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ItemSaveRequest request) {
        validateItemType(request.getItemType());
        Long exists = itemMapper.selectCount(
                new LambdaQueryWrapper<InvItem>().eq(InvItem::getItemCode, request.getItemCode())
        );
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.DUPLICATE_RESOURCE, "Item code already exists");
        }

        InvItem item = new InvItem();
        item.setItemCode(request.getItemCode());
        item.setItemName(request.getItemName());
        item.setItemType(request.getItemType());
        item.setCategory(request.getCategory());
        item.setUnit(StringUtils.hasText(request.getUnit()) ? request.getUnit() : "PCS");
        item.setSpec(request.getSpec());
        item.setStandardCost(request.getStandardCost() != null ? request.getStandardCost() : BigDecimal.ZERO);
        item.setSalePrice(request.getSalePrice() != null ? request.getSalePrice() : BigDecimal.ZERO);
        item.setSafetyStock(request.getSafetyStock() != null ? request.getSafetyStock() : BigDecimal.ZERO);
        item.setDefaultSupplierId(request.getDefaultSupplierId());
        item.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : "ACTIVE");
        itemMapper.insert(item);

        // Initialize stock balance record (total = available = locked = 0)
        InvStock stock = new InvStock();
        stock.setItemId(item.getId());
        stock.setTotalQty(BigDecimal.ZERO);
        stock.setLockedQty(BigDecimal.ZERO);
        stock.setAvailableQty(BigDecimal.ZERO);
        stock.setVersion(0);
        stockMapper.insert(stock);

        return item.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ItemSaveRequest request) {
        validateItemType(request.getItemType());
        InvItem item = getRequired(id);
        item.setItemName(request.getItemName());
        item.setItemType(request.getItemType());
        item.setCategory(request.getCategory());
        if (StringUtils.hasText(request.getUnit())) {
            item.setUnit(request.getUnit());
        }
        item.setSpec(request.getSpec());
        if (request.getStandardCost() != null) {
            item.setStandardCost(request.getStandardCost());
        }
        if (request.getSalePrice() != null) {
            item.setSalePrice(request.getSalePrice());
        }
        if (request.getSafetyStock() != null) {
            item.setSafetyStock(request.getSafetyStock());
        }
        item.setDefaultSupplierId(request.getDefaultSupplierId());
        if (StringUtils.hasText(request.getStatus())) {
            item.setStatus(request.getStatus());
        }
        itemMapper.updateById(item);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        InvStock stock = stockMapper.selectOne(new LambdaQueryWrapper<InvStock>().eq(InvStock::getItemId, id));
        if (stock != null && stock.getTotalQty().compareTo(BigDecimal.ZERO) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "Cannot delete item with positive stock balance");
        }
        itemMapper.deleteById(id);
    }

    private void validateItemType(String itemType) {
        if (!VALID_ITEM_TYPES.contains(itemType)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "Invalid itemType: " + itemType);
        }
    }
}
