package com.nexus.erp.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.context.UserContext;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.common.id.SegmentIdGenerator;
import com.nexus.erp.inventory.dto.StocktakeCreateRequest;
import com.nexus.erp.inventory.dto.StocktakeDetailVO;
import com.nexus.erp.inventory.entity.InvItem;
import com.nexus.erp.inventory.entity.InvStock;
import com.nexus.erp.inventory.entity.InvStocktake;
import com.nexus.erp.inventory.entity.InvStocktakeItem;
import com.nexus.erp.inventory.facade.InventoryFacade;
import com.nexus.erp.inventory.mapper.InvStocktakeItemMapper;
import com.nexus.erp.inventory.mapper.InvStocktakeMapper;
import com.nexus.erp.security.datascope.DataScopeHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InvStocktakeService {

    private final InvStocktakeMapper stocktakeMapper;
    private final InvStocktakeItemMapper stocktakeItemMapper;
    private final InventoryFacade inventoryFacade;
    private final SegmentIdGenerator idGenerator;

    public PageResult<InvStocktake> page(PageQuery query, String status, String keyword) {
        LambdaQueryWrapper<InvStocktake> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(status)) {
            wrapper.eq(InvStocktake::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(InvStocktake::getStocktakeNo, keyword);
        }
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(InvStocktake::getId);
        return PageResult.of(stocktakeMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public StocktakeDetailVO detail(Long id) {
        InvStocktake stocktake = getRequired(id);
        List<InvStocktakeItem> items = stocktakeItemMapper.selectList(
                new LambdaQueryWrapper<InvStocktakeItem>()
                        .eq(InvStocktakeItem::getStocktakeId, id)
                        .orderByAsc(InvStocktakeItem::getId)
        );
        return new StocktakeDetailVO(stocktake, items);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(StocktakeCreateRequest request) {
        InvStocktake st = new InvStocktake();
        st.setStocktakeNo(idGenerator.nextCode("stocktake_no", "ST"));
        st.setDeptId(UserContext.getDeptId());
        st.setOwnerId(UserContext.getUserId());
        st.setStatus("DRAFT");
        st.setRemark(request.getRemark());
        stocktakeMapper.insert(st);

        LocalDateTime now = LocalDateTime.now();
        for (StocktakeCreateRequest.LineItem line : request.getItems()) {
            InvItem item = inventoryFacade.getItemRequired(line.getItemId());
            InvStock stock = inventoryFacade.getStockRequired(line.getItemId());
            BigDecimal bookQty = stock.getTotalQty();
            BigDecimal diffQty = line.getActualQty().subtract(bookQty);

            InvStocktakeItem stItem = new InvStocktakeItem();
            stItem.setStocktakeId(st.getId());
            stItem.setItemId(item.getId());
            stItem.setBookQty(bookQty);
            stItem.setActualQty(line.getActualQty());
            stItem.setDiffQty(diffQty);
            stItem.setUnitCostSnapshot(item.getStandardCost());
            stItem.setCreatedAt(now);
            stocktakeItemMapper.insert(stItem);
        }
        return st.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        InvStocktake st = getRequired(id);
        if (!"DRAFT".equals(st.getStatus()) && !"REJECTED".equals(st.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only DRAFT/REJECTED stocktake can be submitted");
        }
        st.setStatus("PENDING_APPROVAL");
        stocktakeMapper.updateById(st);
    }

    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id) {
        InvStocktake st = getRequired(id);
        if (!"PENDING_APPROVAL".equals(st.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only PENDING_APPROVAL stocktake can be approved");
        }
        List<InvStocktakeItem> items = stocktakeItemMapper.selectList(
                new LambdaQueryWrapper<InvStocktakeItem>().eq(InvStocktakeItem::getStocktakeId, id)
        );
        for (InvStocktakeItem item : items) {
            int cmp = item.getDiffQty().compareTo(BigDecimal.ZERO);
            if (cmp > 0) {
                inventoryFacade.inbound(item.getItemId(), item.getDiffQty(), "STOCKTAKE_GAIN",
                        item.getUnitCostSnapshot(), "STOCKTAKE", st.getId(), st.getStocktakeNo(), "盘盈入库");
            } else if (cmp < 0) {
                inventoryFacade.outboundAvailable(item.getItemId(), item.getDiffQty().abs(), "STOCKTAKE_LOSS",
                        "STOCKTAKE", st.getId(), st.getStocktakeNo(), "盘亏出库");
            }
        }
        st.setStatus("APPROVED");
        st.setApprovedBy(UserContext.getUserId());
        st.setApprovedAt(LocalDateTime.now());
        stocktakeMapper.updateById(st);
    }

    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, String remark) {
        InvStocktake st = getRequired(id);
        if (!"PENDING_APPROVAL".equals(st.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only PENDING_APPROVAL stocktake can be rejected");
        }
        st.setStatus("REJECTED");
        if (StringUtils.hasText(remark)) {
            st.setRemark(remark);
        }
        stocktakeMapper.updateById(st);
    }

    private InvStocktake getRequired(Long id) {
        InvStocktake st = stocktakeMapper.selectById(id);
        if (st == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Stocktake not found: " + id);
        }
        return st;
    }
}
