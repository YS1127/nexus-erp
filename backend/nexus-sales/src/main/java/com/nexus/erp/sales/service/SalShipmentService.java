package com.nexus.erp.sales.service;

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
import com.nexus.erp.sales.dto.SalShipmentCreateRequest;
import com.nexus.erp.sales.dto.SalShipmentDetailVO;
import com.nexus.erp.sales.entity.SalCustomer;
import com.nexus.erp.sales.entity.SalOrder;
import com.nexus.erp.sales.entity.SalOrderItem;
import com.nexus.erp.sales.entity.SalShipment;
import com.nexus.erp.sales.entity.SalShipmentItem;
import com.nexus.erp.sales.event.SalesShipmentCompletedEvent;
import com.nexus.erp.sales.mapper.SalOrderItemMapper;
import com.nexus.erp.sales.mapper.SalOrderMapper;
import com.nexus.erp.sales.mapper.SalShipmentItemMapper;
import com.nexus.erp.sales.mapper.SalShipmentMapper;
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
public class SalShipmentService {

    private final SalShipmentMapper shipmentMapper;
    private final SalShipmentItemMapper shipmentItemMapper;
    private final SalOrderMapper orderMapper;
    private final SalOrderItemMapper orderItemMapper;
    private final SalOrderService orderService;
    private final SalCustomerService customerService;
    private final InventoryFacade inventoryFacade;
    private final SegmentIdGenerator idGenerator;
    private final ApplicationEventPublisher eventPublisher;

    public PageResult<SalShipment> page(PageQuery query, Long customerId, Long soId, String status, String keyword) {
        LambdaQueryWrapper<SalShipment> wrapper = new LambdaQueryWrapper<>();
        if (customerId != null) {
            wrapper.eq(SalShipment::getCustomerId, customerId);
        }
        if (soId != null) {
            wrapper.eq(SalShipment::getSoId, soId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(SalShipment::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(SalShipment::getShipmentNo, keyword);
        }
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(SalShipment::getId);
        return PageResult.of(shipmentMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public SalShipmentDetailVO detail(Long id) {
        SalShipment shipment = getRequired(id);
        List<SalShipmentItem> items = shipmentItemMapper.selectList(
                new LambdaQueryWrapper<SalShipmentItem>()
                        .eq(SalShipmentItem::getShipmentId, id)
                        .orderByAsc(SalShipmentItem::getId)
        );
        return new SalShipmentDetailVO(shipment, items);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long ship(SalShipmentCreateRequest request) {
        SalOrder so = orderService.getRequired(request.getSoId());
        if (!"APPROVED".equals(so.getStatus()) && !"PARTIAL_SHIPPED".equals(so.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Only APPROVED or PARTIAL_SHIPPED sales order can be shipped");
        }
        SalCustomer customer = customerService.getRequired(so.getCustomerId());

        List<SalOrderItem> soItems = orderItemMapper.selectList(
                new LambdaQueryWrapper<SalOrderItem>().eq(SalOrderItem::getSoId, so.getId())
        );
        Map<Long, SalOrderItem> soItemMap = soItems.stream()
                .collect(Collectors.toMap(SalOrderItem::getId, Function.identity()));

        LocalDateTime now = LocalDateTime.now();
        SalShipment shipment = new SalShipment();
        shipment.setShipmentNo(idGenerator.nextCode("shipment_no", "SH"));
        shipment.setSoId(so.getId());
        shipment.setCustomerId(so.getCustomerId());
        shipment.setDeptId(UserContext.getDeptId() != null ? UserContext.getDeptId() : so.getDeptId());
        shipment.setOwnerId(UserContext.getUserId() != null ? UserContext.getUserId() : so.getOwnerId());
        shipment.setCarrier(request.getCarrier());
        shipment.setTrackingNo(request.getTrackingNo());
        shipment.setTotalAmount(BigDecimal.ZERO);
        shipment.setShippedAt(now);
        shipment.setStatus("SHIPPED");
        shipment.setRemark(request.getRemark());
        shipmentMapper.insert(shipment);

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (SalShipmentCreateRequest.LineItem line : request.getItems()) {
            SalOrderItem soItem = soItemMap.get(line.getSoItemId());
            if (soItem == null) {
                throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Sales order item not found: " + line.getSoItemId());
            }
            BigDecimal remaining = soItem.getOrderQty().subtract(soItem.getShippedQty());
            if (line.getShipQty().compareTo(remaining) > 0) {
                throw new BizException(ErrorCode.BAD_REQUEST,
                        "Ship quantity exceeds remaining quantity (" + remaining + ")");
            }

            // Deduct from locked stock first, then remaining from available stock
            BigDecimal fromLocked = line.getShipQty().min(soItem.getLockedQty());
            BigDecimal fromAvailable = line.getShipQty().subtract(fromLocked);
            if (fromLocked.compareTo(BigDecimal.ZERO) > 0) {
                inventoryFacade.deductLockedStock(soItem.getItemId(), fromLocked, "SALES_OUT",
                        "SAL_SHIPMENT", shipment.getId(), shipment.getShipmentNo(),
                        "销售发货(扣减锁定) SO:" + so.getSoNo());
                soItem.setLockedQty(soItem.getLockedQty().subtract(fromLocked));
            }
            if (fromAvailable.compareTo(BigDecimal.ZERO) > 0) {
                inventoryFacade.outboundAvailable(soItem.getItemId(), fromAvailable, "SALES_OUT",
                        "SAL_SHIPMENT", shipment.getId(), shipment.getShipmentNo(),
                        "销售发货(扣减可用) SO:" + so.getSoNo());
            }

            BigDecimal lineAmount = line.getShipQty().multiply(soItem.getUnitPrice()).setScale(2, RoundingMode.HALF_UP);
            SalShipmentItem sItem = new SalShipmentItem();
            sItem.setShipmentId(shipment.getId());
            sItem.setSoItemId(soItem.getId());
            sItem.setItemId(soItem.getItemId());
            sItem.setShipQty(line.getShipQty());
            sItem.setUnitPrice(soItem.getUnitPrice());
            sItem.setUnitCostSnapshot(soItem.getUnitCostSnapshot());
            sItem.setAmount(lineAmount);
            sItem.setCreatedAt(now);
            shipmentItemMapper.insert(sItem);

            soItem.setShippedQty(soItem.getShippedQty().add(line.getShipQty()));
            orderItemMapper.updateById(soItem);

            totalAmount = totalAmount.add(lineAmount);
        }

        shipment.setTotalAmount(totalAmount);
        shipmentMapper.updateById(shipment);

        boolean allShipped = soItems.stream()
                .allMatch(item -> item.getShippedQty().compareTo(item.getOrderQty()) >= 0);
        so.setStatus(allShipped ? "SHIPPED" : "PARTIAL_SHIPPED");
        orderMapper.updateById(so);

        eventPublisher.publishEvent(new SalesShipmentCompletedEvent(
                TenantContext.getTenantId(),
                shipment.getId(),
                shipment.getShipmentNo(),
                so.getId(),
                so.getCustomerId(),
                customer.getCreditDays(),
                totalAmount,
                shipment.getDeptId(),
                shipment.getOwnerId(),
                now
        ));

        return shipment.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void sign(Long id) {
        SalShipment shipment = getRequired(id);
        if (!"SHIPPED".equals(shipment.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only SHIPPED shipment can be signed");
        }
        shipment.setStatus("SIGNED");
        shipment.setSignedAt(LocalDateTime.now());
        shipmentMapper.updateById(shipment);
    }

    private SalShipment getRequired(Long id) {
        SalShipment shipment = shipmentMapper.selectById(id);
        if (shipment == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Sales shipment not found: " + id);
        }
        return shipment;
    }
}
