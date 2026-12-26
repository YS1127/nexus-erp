package com.nexus.erp.sales.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.context.UserContext;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.common.id.SegmentIdGenerator;
import com.nexus.erp.inventory.entity.InvItem;
import com.nexus.erp.inventory.facade.InventoryFacade;
import com.nexus.erp.sales.dto.SalOrderDetailVO;
import com.nexus.erp.sales.dto.SalOrderSaveRequest;
import com.nexus.erp.sales.entity.SalCustomer;
import com.nexus.erp.sales.entity.SalOrder;
import com.nexus.erp.sales.entity.SalOrderItem;
import com.nexus.erp.sales.facade.SalesFacade;
import com.nexus.erp.sales.mapper.SalOrderItemMapper;
import com.nexus.erp.sales.mapper.SalOrderMapper;
import com.nexus.erp.security.datascope.DataScopeHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SalOrderService implements SalesFacade {

    private final SalOrderMapper orderMapper;
    private final SalOrderItemMapper orderItemMapper;
    private final SalCustomerService customerService;
    private final InventoryFacade inventoryFacade;
    private final SegmentIdGenerator idGenerator;

    public PageResult<SalOrder> page(PageQuery query, Long customerId, String status, String keyword) {
        LambdaQueryWrapper<SalOrder> wrapper = new LambdaQueryWrapper<>();
        if (customerId != null) {
            wrapper.eq(SalOrder::getCustomerId, customerId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(SalOrder::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(SalOrder::getSoNo, keyword);
        }
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(SalOrder::getId);
        return PageResult.of(orderMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public SalOrderDetailVO detail(Long id) {
        SalOrder order = getRequired(id);
        List<SalOrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<SalOrderItem>()
                        .eq(SalOrderItem::getSoId, id)
                        .orderByAsc(SalOrderItem::getId)
        );
        return new SalOrderDetailVO(order, items);
    }

    public SalOrder getRequired(Long id) {
        SalOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Sales order not found: " + id);
        }
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(SalOrderSaveRequest request) {
        SalCustomer customer = customerService.getRequired(request.getCustomerId());

        SalOrder so = new SalOrder();
        so.setSoNo(idGenerator.nextCode("so_no", "SO"));
        so.setCustomerId(customer.getId());
        so.setDeptId(UserContext.getDeptId());
        so.setOwnerId(UserContext.getUserId());
        so.setRegionSnapshot(customer.getRegion());
        so.setOrderDate(request.getOrderDate() != null ? request.getOrderDate() : LocalDate.now());
        so.setDueDate(request.getDueDate());
        so.setStatus("DRAFT");
        so.setRemark(request.getRemark());
        so.setTotalAmount(BigDecimal.ZERO);
        so.setTotalCostSnapshot(BigDecimal.ZERO);
        orderMapper.insert(so);

        Totals totals = insertItems(so.getId(), request.getItems());
        so.setTotalAmount(totals.amount());
        so.setTotalCostSnapshot(totals.cost());
        orderMapper.updateById(so);
        return so.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SalOrderSaveRequest request) {
        SalOrder so = getRequired(id);
        if (!"DRAFT".equals(so.getStatus()) && !"REJECTED".equals(so.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only DRAFT/REJECTED sales order can be edited");
        }
        SalCustomer customer = customerService.getRequired(request.getCustomerId());
        so.setCustomerId(customer.getId());
        so.setRegionSnapshot(customer.getRegion());
        if (request.getOrderDate() != null) {
            so.setOrderDate(request.getOrderDate());
        }
        so.setDueDate(request.getDueDate());
        so.setRemark(request.getRemark());

        orderItemMapper.delete(new LambdaQueryWrapper<SalOrderItem>().eq(SalOrderItem::getSoId, id));
        Totals totals = insertItems(id, request.getItems());
        so.setTotalAmount(totals.amount());
        so.setTotalCostSnapshot(totals.cost());
        orderMapper.updateById(so);
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        SalOrder so = getRequired(id);
        if (!"DRAFT".equals(so.getStatus()) && !"REJECTED".equals(so.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only DRAFT/REJECTED sales order can be submitted");
        }
        so.setStatus("PENDING_APPROVAL");
        orderMapper.updateById(so);
    }

    /**
     * Approves the sales order and locks available finished-goods stock up to orderQty.
     * If available stock is less than orderQty (e.g. make-to-order), locks whatever is currently available.
     */
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id) {
        SalOrder so = getRequired(id);
        if (!"PENDING_APPROVAL".equals(so.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only PENDING_APPROVAL sales order can be approved");
        }
        List<SalOrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<SalOrderItem>().eq(SalOrderItem::getSoId, id)
        );
        for (SalOrderItem item : items) {
            BigDecimal available = inventoryFacade.getAvailableQty(item.getItemId());
            BigDecimal toLock = available.min(item.getOrderQty());
            if (toLock.compareTo(BigDecimal.ZERO) > 0) {
                inventoryFacade.lockStock(item.getItemId(), toLock, "SALES_ORDER", so.getId(), so.getSoNo());
                item.setLockedQty(toLock);
                orderItemMapper.updateById(item);
            }
        }
        so.setStatus("APPROVED");
        so.setApprovedBy(UserContext.getUserId());
        so.setApprovedAt(LocalDateTime.now());
        orderMapper.updateById(so);
    }

    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, String remark) {
        SalOrder so = getRequired(id);
        if (!"PENDING_APPROVAL".equals(so.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only PENDING_APPROVAL sales order can be rejected");
        }
        so.setStatus("REJECTED");
        if (StringUtils.hasText(remark)) {
            so.setRemark(remark);
        }
        orderMapper.updateById(so);
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        SalOrder so = getRequired(id);
        if (!"DRAFT".equals(so.getStatus()) && !"REJECTED".equals(so.getStatus()) && !"APPROVED".equals(so.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Sales order cannot be cancelled in status: " + so.getStatus());
        }
        // Release any locked stock
        List<SalOrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<SalOrderItem>().eq(SalOrderItem::getSoId, id)
        );
        for (SalOrderItem item : items) {
            if (item.getLockedQty() != null && item.getLockedQty().compareTo(BigDecimal.ZERO) > 0) {
                inventoryFacade.unlockStock(item.getItemId(), item.getLockedQty(), "SALES_ORDER_CANCEL", so.getId(), so.getSoNo());
                item.setLockedQty(BigDecimal.ZERO);
                orderItemMapper.updateById(item);
            }
        }
        so.setStatus("CANCELLED");
        orderMapper.updateById(so);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markOrderCompletedIfShipped(Long soId) {
        SalOrder so = orderMapper.selectById(soId);
        if (so != null && "SHIPPED".equals(so.getStatus())) {
            so.setStatus("COMPLETED");
            orderMapper.updateById(so);
        }
    }

    private Totals insertItems(Long soId, List<SalOrderSaveRequest.LineItem> lines) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalCost = BigDecimal.ZERO;
        LocalDateTime now = LocalDateTime.now();

        for (SalOrderSaveRequest.LineItem line : lines) {
            InvItem invItem = inventoryFacade.getItemRequired(line.getItemId());
            BigDecimal amount = line.getOrderQty().multiply(line.getUnitPrice()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal cost = line.getOrderQty().multiply(invItem.getStandardCost()).setScale(2, RoundingMode.HALF_UP);

            SalOrderItem item = new SalOrderItem();
            item.setSoId(soId);
            item.setItemId(invItem.getId());
            item.setOrderQty(line.getOrderQty());
            item.setLockedQty(BigDecimal.ZERO);
            item.setShippedQty(BigDecimal.ZERO);
            item.setReturnedQty(BigDecimal.ZERO);
            item.setUnitPrice(line.getUnitPrice());
            item.setUnitCostSnapshot(invItem.getStandardCost());
            item.setAmount(amount);
            item.setCreatedAt(now);
            orderItemMapper.insert(item);

            totalAmount = totalAmount.add(amount);
            totalCost = totalCost.add(cost);
        }
        return new Totals(totalAmount, totalCost);
    }

    private record Totals(BigDecimal amount, BigDecimal cost) {
    }
}
