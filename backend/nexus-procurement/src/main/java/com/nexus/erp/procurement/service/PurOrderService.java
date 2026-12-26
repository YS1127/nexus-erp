package com.nexus.erp.procurement.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.context.UserContext;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.common.id.SegmentIdGenerator;
import com.nexus.erp.inventory.facade.InventoryFacade;
import com.nexus.erp.procurement.dto.PurOrderDetailVO;
import com.nexus.erp.procurement.dto.PurOrderSaveRequest;
import com.nexus.erp.procurement.entity.PurOrder;
import com.nexus.erp.procurement.entity.PurOrderItem;
import com.nexus.erp.procurement.facade.ProcurementFacade;
import com.nexus.erp.procurement.mapper.PurOrderItemMapper;
import com.nexus.erp.procurement.mapper.PurOrderMapper;
import com.nexus.erp.security.datascope.DataScopeHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PurOrderService implements ProcurementFacade {

    private final PurOrderMapper orderMapper;
    private final PurOrderItemMapper orderItemMapper;
    private final PurSupplierService supplierService;
    private final InventoryFacade inventoryFacade;
    private final SegmentIdGenerator idGenerator;

    public PageResult<PurOrder> page(PageQuery query, Long supplierId, String status, String keyword) {
        LambdaQueryWrapper<PurOrder> wrapper = new LambdaQueryWrapper<>();
        if (supplierId != null) {
            wrapper.eq(PurOrder::getSupplierId, supplierId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(PurOrder::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(PurOrder::getPoNo, keyword);
        }
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(PurOrder::getId);
        return PageResult.of(orderMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public PurOrderDetailVO detail(Long id) {
        PurOrder order = getRequired(id);
        List<PurOrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<PurOrderItem>()
                        .eq(PurOrderItem::getPoId, id)
                        .orderByAsc(PurOrderItem::getId)
        );
        return new PurOrderDetailVO(order, items);
    }

    public PurOrder getRequired(Long id) {
        PurOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Purchase order not found: " + id);
        }
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(PurOrderSaveRequest request) {
        supplierService.getRequired(request.getSupplierId());

        PurOrder po = new PurOrder();
        po.setPoNo(idGenerator.nextCode("po_no", "PO"));
        po.setSupplierId(request.getSupplierId());
        po.setDeptId(UserContext.getDeptId());
        po.setOwnerId(UserContext.getUserId());
        po.setSourceType("MANUAL");
        po.setExpectedDate(request.getExpectedDate());
        po.setStatus("DRAFT");
        po.setRemark(request.getRemark());
        po.setTotalAmount(BigDecimal.ZERO);
        orderMapper.insert(po);

        BigDecimal total = insertItems(po.getId(), request.getItems());
        po.setTotalAmount(total);
        orderMapper.updateById(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createMrpDraftOrder(Long supplierId, Long sourcePlanId, List<MrpOrderLine> items, String remark) {
        supplierService.getRequired(supplierId);

        PurOrder po = new PurOrder();
        po.setPoNo(idGenerator.nextCode("po_no", "PO"));
        po.setSupplierId(supplierId);
        po.setDeptId(UserContext.getDeptId());
        po.setOwnerId(UserContext.getUserId());
        po.setSourceType("MRP");
        po.setSourceRefId(sourcePlanId);
        po.setStatus("DRAFT");
        po.setRemark(remark);
        po.setTotalAmount(BigDecimal.ZERO);
        orderMapper.insert(po);

        BigDecimal total = BigDecimal.ZERO;
        LocalDateTime now = LocalDateTime.now();
        for (MrpOrderLine line : items) {
            inventoryFacade.getItemRequired(line.itemId());
            BigDecimal amount = line.orderQty().multiply(line.unitPrice()).setScale(2, RoundingMode.HALF_UP);
            PurOrderItem item = new PurOrderItem();
            item.setPoId(po.getId());
            item.setItemId(line.itemId());
            item.setOrderQty(line.orderQty());
            item.setReceivedQty(BigDecimal.ZERO);
            item.setUnitPrice(line.unitPrice());
            item.setAmount(amount);
            item.setCreatedAt(now);
            orderItemMapper.insert(item);
            total = total.add(amount);
        }

        po.setTotalAmount(total);
        orderMapper.updateById(po);
        return po.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, PurOrderSaveRequest request) {
        PurOrder po = getRequired(id);
        if (!"DRAFT".equals(po.getStatus()) && !"REJECTED".equals(po.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only DRAFT/REJECTED PO can be edited");
        }
        supplierService.getRequired(request.getSupplierId());
        po.setSupplierId(request.getSupplierId());
        po.setExpectedDate(request.getExpectedDate());
        po.setRemark(request.getRemark());

        orderItemMapper.delete(new LambdaQueryWrapper<PurOrderItem>().eq(PurOrderItem::getPoId, id));
        BigDecimal total = insertItems(id, request.getItems());
        po.setTotalAmount(total);
        orderMapper.updateById(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        PurOrder po = getRequired(id);
        if (!"DRAFT".equals(po.getStatus()) && !"REJECTED".equals(po.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only DRAFT/REJECTED PO can be submitted");
        }
        po.setStatus("PENDING_APPROVAL");
        orderMapper.updateById(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id) {
        PurOrder po = getRequired(id);
        if (!"PENDING_APPROVAL".equals(po.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only PENDING_APPROVAL PO can be approved");
        }
        po.setStatus("APPROVED");
        po.setApprovedBy(UserContext.getUserId());
        po.setApprovedAt(LocalDateTime.now());
        orderMapper.updateById(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, String remark) {
        PurOrder po = getRequired(id);
        if (!"PENDING_APPROVAL".equals(po.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only PENDING_APPROVAL PO can be rejected");
        }
        po.setStatus("REJECTED");
        if (StringUtils.hasText(remark)) {
            po.setRemark(remark);
        }
        orderMapper.updateById(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        PurOrder po = getRequired(id);
        if (!"DRAFT".equals(po.getStatus()) && !"REJECTED".equals(po.getStatus()) && !"APPROVED".equals(po.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "PO cannot be cancelled in status: " + po.getStatus());
        }
        po.setStatus("CANCELLED");
        orderMapper.updateById(po);
    }

    private BigDecimal insertItems(Long poId, List<PurOrderSaveRequest.LineItem> lines) {
        BigDecimal total = BigDecimal.ZERO;
        LocalDateTime now = LocalDateTime.now();
        for (PurOrderSaveRequest.LineItem line : lines) {
            inventoryFacade.getItemRequired(line.getItemId());
            BigDecimal amount = line.getOrderQty().multiply(line.getUnitPrice()).setScale(2, RoundingMode.HALF_UP);
            PurOrderItem item = new PurOrderItem();
            item.setPoId(poId);
            item.setItemId(line.getItemId());
            item.setOrderQty(line.getOrderQty());
            item.setReceivedQty(BigDecimal.ZERO);
            item.setUnitPrice(line.getUnitPrice());
            item.setAmount(amount);
            item.setCreatedAt(now);
            orderItemMapper.insert(item);
            total = total.add(amount);
        }
        return total;
    }
}
