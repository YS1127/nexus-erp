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
import com.nexus.erp.sales.dto.SalReturnCreateRequest;
import com.nexus.erp.sales.dto.SalReturnDetailVO;
import com.nexus.erp.sales.entity.SalOrder;
import com.nexus.erp.sales.entity.SalOrderItem;
import com.nexus.erp.sales.entity.SalReturn;
import com.nexus.erp.sales.entity.SalReturnItem;
import com.nexus.erp.sales.event.SalesReturnApprovedEvent;
import com.nexus.erp.sales.mapper.SalOrderItemMapper;
import com.nexus.erp.sales.mapper.SalReturnItemMapper;
import com.nexus.erp.sales.mapper.SalReturnMapper;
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
public class SalReturnService {

    private final SalReturnMapper returnMapper;
    private final SalReturnItemMapper returnItemMapper;
    private final SalOrderItemMapper orderItemMapper;
    private final SalOrderService orderService;
    private final InventoryFacade inventoryFacade;
    private final SegmentIdGenerator idGenerator;
    private final ApplicationEventPublisher eventPublisher;

    public PageResult<SalReturn> page(PageQuery query, Long customerId, Long soId, String status, String keyword) {
        LambdaQueryWrapper<SalReturn> wrapper = new LambdaQueryWrapper<>();
        if (customerId != null) {
            wrapper.eq(SalReturn::getCustomerId, customerId);
        }
        if (soId != null) {
            wrapper.eq(SalReturn::getSoId, soId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(SalReturn::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(SalReturn::getReturnNo, keyword);
        }
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(SalReturn::getId);
        return PageResult.of(returnMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public SalReturnDetailVO detail(Long id) {
        SalReturn sr = getRequired(id);
        List<SalReturnItem> items = returnItemMapper.selectList(
                new LambdaQueryWrapper<SalReturnItem>()
                        .eq(SalReturnItem::getReturnId, id)
                        .orderByAsc(SalReturnItem::getId)
        );
        return new SalReturnDetailVO(sr, items);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(SalReturnCreateRequest request) {
        SalOrder so = orderService.getRequired(request.getSoId());
        List<SalOrderItem> soItems = orderItemMapper.selectList(
                new LambdaQueryWrapper<SalOrderItem>().eq(SalOrderItem::getSoId, so.getId())
        );
        Map<Long, SalOrderItem> soItemMap = soItems.stream()
                .collect(Collectors.toMap(SalOrderItem::getId, Function.identity()));

        SalReturn sr = new SalReturn();
        sr.setReturnNo(idGenerator.nextCode("return_no", "SR"));
        sr.setSoId(so.getId());
        sr.setCustomerId(so.getCustomerId());
        sr.setDeptId(UserContext.getDeptId() != null ? UserContext.getDeptId() : so.getDeptId());
        sr.setOwnerId(UserContext.getUserId() != null ? UserContext.getUserId() : so.getOwnerId());
        sr.setReason(request.getReason());
        sr.setStatus("DRAFT");
        sr.setTotalAmount(BigDecimal.ZERO);
        returnMapper.insert(sr);

        BigDecimal totalAmount = BigDecimal.ZERO;
        LocalDateTime now = LocalDateTime.now();
        for (SalReturnCreateRequest.LineItem line : request.getItems()) {
            SalOrderItem soItem = soItemMap.get(line.getSoItemId());
            if (soItem == null) {
                throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Sales order item not found: " + line.getSoItemId());
            }
            BigDecimal returnable = soItem.getShippedQty().subtract(soItem.getReturnedQty());
            if (line.getReturnQty().compareTo(returnable) > 0) {
                throw new BizException(ErrorCode.BAD_REQUEST,
                        "Return quantity exceeds returnable quantity (" + returnable + ")");
            }
            BigDecimal amount = line.getReturnQty().multiply(soItem.getUnitPrice()).setScale(2, RoundingMode.HALF_UP);
            SalReturnItem rItem = new SalReturnItem();
            rItem.setReturnId(sr.getId());
            rItem.setSoItemId(soItem.getId());
            rItem.setItemId(soItem.getItemId());
            rItem.setReturnQty(line.getReturnQty());
            rItem.setUnitPrice(soItem.getUnitPrice());
            rItem.setAmount(amount);
            rItem.setCreatedAt(now);
            returnItemMapper.insert(rItem);
            totalAmount = totalAmount.add(amount);
        }

        sr.setTotalAmount(totalAmount);
        returnMapper.updateById(sr);
        return sr.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        SalReturn sr = getRequired(id);
        if (!"DRAFT".equals(sr.getStatus()) && !"REJECTED".equals(sr.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only DRAFT/REJECTED return can be submitted");
        }
        sr.setStatus("PENDING_APPROVAL");
        returnMapper.updateById(sr);
    }

    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id) {
        SalReturn sr = getRequired(id);
        if (!"PENDING_APPROVAL".equals(sr.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only PENDING_APPROVAL return can be approved");
        }
        List<SalReturnItem> items = returnItemMapper.selectList(
                new LambdaQueryWrapper<SalReturnItem>().eq(SalReturnItem::getReturnId, id)
        );
        for (SalReturnItem rItem : items) {
            SalOrderItem soItem = orderItemMapper.selectById(rItem.getSoItemId());
            if (soItem != null) {
                BigDecimal returnable = soItem.getShippedQty().subtract(soItem.getReturnedQty());
                if (rItem.getReturnQty().compareTo(returnable) > 0) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "Return quantity exceeds remaining returnable quantity");
                }
                soItem.setReturnedQty(soItem.getReturnedQty().add(rItem.getReturnQty()));
                orderItemMapper.updateById(soItem);
                inventoryFacade.inbound(rItem.getItemId(), rItem.getReturnQty(), "SALES_RETURN_IN",
                        soItem.getUnitCostSnapshot(), "SAL_RETURN", sr.getId(), sr.getReturnNo(),
                        "销售退货入库:" + sr.getReturnNo());
            }
        }
        sr.setStatus("APPROVED");
        sr.setApprovedBy(UserContext.getUserId());
        sr.setApprovedAt(LocalDateTime.now());
        returnMapper.updateById(sr);

        eventPublisher.publishEvent(new SalesReturnApprovedEvent(
                TenantContext.getTenantId(),
                sr.getId(),
                sr.getReturnNo(),
                sr.getSoId(),
                sr.getCustomerId(),
                sr.getTotalAmount()
        ));
    }

    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, String reason) {
        SalReturn sr = getRequired(id);
        if (!"PENDING_APPROVAL".equals(sr.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only PENDING_APPROVAL return can be rejected");
        }
        sr.setStatus("REJECTED");
        if (StringUtils.hasText(reason)) {
            sr.setReason(reason);
        }
        returnMapper.updateById(sr);
    }

    private SalReturn getRequired(Long id) {
        SalReturn sr = returnMapper.selectById(id);
        if (sr == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Sales return not found: " + id);
        }
        return sr;
    }
}
