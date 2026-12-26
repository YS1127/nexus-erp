package com.nexus.erp.procurement.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.context.TenantContext;
import com.nexus.erp.common.context.UserContext;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.common.id.SegmentIdGenerator;
import com.nexus.erp.inventory.facade.InventoryFacade;
import com.nexus.erp.procurement.dto.PurReceiptCreateRequest;
import com.nexus.erp.procurement.dto.PurReceiptDetailVO;
import com.nexus.erp.procurement.dto.SupplierReconciliationVO;
import com.nexus.erp.procurement.entity.PurOrder;
import com.nexus.erp.procurement.entity.PurOrderItem;
import com.nexus.erp.procurement.entity.PurReceipt;
import com.nexus.erp.procurement.entity.PurReceiptItem;
import com.nexus.erp.procurement.entity.PurSupplier;
import com.nexus.erp.procurement.event.PurchaseReceiptCompletedEvent;
import com.nexus.erp.procurement.mapper.PurOrderItemMapper;
import com.nexus.erp.procurement.mapper.PurOrderMapper;
import com.nexus.erp.procurement.mapper.PurReceiptItemMapper;
import com.nexus.erp.procurement.mapper.PurReceiptMapper;
import com.nexus.erp.procurement.mapper.PurSupplierMapper;
import com.nexus.erp.security.datascope.DataScopeHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PurReceiptService {

    private final PurReceiptMapper receiptMapper;
    private final PurReceiptItemMapper receiptItemMapper;
    private final PurOrderMapper orderMapper;
    private final PurOrderItemMapper orderItemMapper;
    private final PurSupplierMapper supplierMapper;
    private final PurOrderService orderService;
    private final PurSupplierService supplierService;
    private final InventoryFacade inventoryFacade;
    private final SegmentIdGenerator idGenerator;
    private final ApplicationEventPublisher eventPublisher;

    public PageResult<PurReceipt> page(PageQuery query, Long supplierId, Long poId, String keyword) {
        LambdaQueryWrapper<PurReceipt> wrapper = new LambdaQueryWrapper<>();
        if (supplierId != null) {
            wrapper.eq(PurReceipt::getSupplierId, supplierId);
        }
        if (poId != null) {
            wrapper.eq(PurReceipt::getPoId, poId);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(PurReceipt::getReceiptNo, keyword);
        }
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(PurReceipt::getId);
        return PageResult.of(receiptMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public PurReceiptDetailVO detail(Long id) {
        PurReceipt receipt = receiptMapper.selectById(id);
        if (receipt == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Purchase receipt not found: " + id);
        }
        List<PurReceiptItem> items = receiptItemMapper.selectList(
                new LambdaQueryWrapper<PurReceiptItem>()
                        .eq(PurReceiptItem::getReceiptId, id)
                        .orderByAsc(PurReceiptItem::getId)
        );
        return new PurReceiptDetailVO(receipt, items);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long receive(PurReceiptCreateRequest request) {
        PurOrder po = orderService.getRequired(request.getPoId());
        if (!"APPROVED".equals(po.getStatus()) && !"PARTIAL_RECEIVED".equals(po.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Only APPROVED or PARTIAL_RECEIVED PO can receive goods");
        }
        PurSupplier supplier = supplierService.getRequired(po.getSupplierId());

        List<PurOrderItem> poItems = orderItemMapper.selectList(
                new LambdaQueryWrapper<PurOrderItem>().eq(PurOrderItem::getPoId, po.getId())
        );
        Map<Long, PurOrderItem> poItemMap = poItems.stream()
                .collect(Collectors.toMap(PurOrderItem::getId, Function.identity()));

        LocalDateTime now = LocalDateTime.now();
        PurReceipt receipt = new PurReceipt();
        receipt.setReceiptNo(idGenerator.nextCode("receipt_no", "PR"));
        receipt.setPoId(po.getId());
        receipt.setSupplierId(po.getSupplierId());
        receipt.setDeptId(UserContext.getDeptId() != null ? UserContext.getDeptId() : po.getDeptId());
        receipt.setOwnerId(UserContext.getUserId() != null ? UserContext.getUserId() : po.getOwnerId());
        receipt.setTotalAmount(BigDecimal.ZERO);
        receipt.setReceivedAt(now);
        receipt.setRemark(request.getRemark());
        receiptMapper.insert(receipt);

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (PurReceiptCreateRequest.LineItem line : request.getItems()) {
            PurOrderItem poItem = poItemMap.get(line.getPoItemId());
            if (poItem == null) {
                throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "PO item not found: " + line.getPoItemId());
            }
            BigDecimal remaining = poItem.getOrderQty().subtract(poItem.getReceivedQty());
            if (line.getReceiveQty().compareTo(remaining) > 0) {
                throw new BizException(ErrorCode.BAD_REQUEST,
                        "Receive quantity exceeds remaining quantity (" + remaining + ") for itemId=" + poItem.getItemId());
            }

            BigDecimal lineAmount = line.getReceiveQty().multiply(poItem.getUnitPrice()).setScale(2, RoundingMode.HALF_UP);
            PurReceiptItem rItem = new PurReceiptItem();
            rItem.setReceiptId(receipt.getId());
            rItem.setPoItemId(poItem.getId());
            rItem.setItemId(poItem.getItemId());
            rItem.setReceiveQty(line.getReceiveQty());
            rItem.setUnitPrice(poItem.getUnitPrice());
            rItem.setAmount(lineAmount);
            rItem.setCreatedAt(now);
            receiptItemMapper.insert(rItem);

            // Update PO item received qty
            poItem.setReceivedQty(poItem.getReceivedQty().add(line.getReceiveQty()));
            orderItemMapper.updateById(poItem);

            // Inbound to inventory with PO unit price snapshot
            inventoryFacade.inbound(poItem.getItemId(), line.getReceiveQty(), "PURCHASE_IN",
                    poItem.getUnitPrice(), "PUR_RECEIPT", receipt.getId(), receipt.getReceiptNo(),
                    "采购入库 PO:" + po.getPoNo());

            totalAmount = totalAmount.add(lineAmount);
        }

        receipt.setTotalAmount(totalAmount);
        receiptMapper.updateById(receipt);

        // Update PO status
        boolean allReceived = poItems.stream()
                .allMatch(item -> item.getReceivedQty().compareTo(item.getOrderQty()) >= 0);
        po.setStatus(allReceived ? "COMPLETED" : "PARTIAL_RECEIVED");
        orderMapper.updateById(po);

        // Publish internal domain event for nexus-finance to create AP
        eventPublisher.publishEvent(new PurchaseReceiptCompletedEvent(
                TenantContext.getTenantId(),
                receipt.getId(),
                receipt.getReceiptNo(),
                po.getId(),
                po.getSupplierId(),
                supplier.getPaymentTermsDays(),
                totalAmount,
                receipt.getDeptId(),
                receipt.getOwnerId(),
                now
        ));

        return receipt.getId();
    }

    public List<SupplierReconciliationVO> reconciliation(Long supplierId) {
        LambdaQueryWrapper<PurSupplier> supWrapper = new LambdaQueryWrapper<>();
        if (supplierId != null) {
            supWrapper.eq(PurSupplier::getId, supplierId);
        }
        List<PurSupplier> suppliers = supplierMapper.selectList(supWrapper);

        LambdaQueryWrapper<PurOrder> poWrapper = new LambdaQueryWrapper<PurOrder>()
                .in(PurOrder::getStatus, List.of("APPROVED", "PARTIAL_RECEIVED", "COMPLETED"));
        if (supplierId != null) {
            poWrapper.eq(PurOrder::getSupplierId, supplierId);
        }
        Map<Long, List<PurOrder>> poBySupplier = orderMapper.selectList(poWrapper).stream()
                .collect(Collectors.groupingBy(PurOrder::getSupplierId));

        LambdaQueryWrapper<PurReceipt> recWrapper = new LambdaQueryWrapper<>();
        if (supplierId != null) {
            recWrapper.eq(PurReceipt::getSupplierId, supplierId);
        }
        Map<Long, List<PurReceipt>> recBySupplier = receiptMapper.selectList(recWrapper).stream()
                .collect(Collectors.groupingBy(PurReceipt::getSupplierId));

        return suppliers.stream().map(sup -> {
            List<PurOrder> pos = poBySupplier.getOrDefault(sup.getId(), List.of());
            List<PurReceipt> recs = recBySupplier.getOrDefault(sup.getId(), List.of());

            BigDecimal totalPo = pos.stream().map(PurOrder::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalRec = recs.stream().map(PurReceipt::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal pending = totalPo.subtract(totalRec).max(BigDecimal.ZERO);

            SupplierReconciliationVO vo = new SupplierReconciliationVO();
            vo.setSupplierId(sup.getId());
            vo.setSupplierCode(sup.getSupplierCode());
            vo.setSupplierName(sup.getSupplierName());
            vo.setOrderCount(pos.size());
            vo.setTotalOrderAmount(totalPo);
            vo.setReceiptCount(recs.size());
            vo.setTotalReceivedAmount(totalRec);
            vo.setPendingReceiveAmount(pending);
            return vo;
        }).toList();
    }
}
