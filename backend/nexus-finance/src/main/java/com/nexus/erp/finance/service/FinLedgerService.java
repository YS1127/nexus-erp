package com.nexus.erp.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.context.UserContext;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.common.id.SegmentIdGenerator;
import com.nexus.erp.finance.dto.PaymentWriteOffRequest;
import com.nexus.erp.finance.entity.FinPayable;
import com.nexus.erp.finance.entity.FinPaymentRecord;
import com.nexus.erp.finance.entity.FinReceivable;
import com.nexus.erp.finance.mapper.FinPayableMapper;
import com.nexus.erp.finance.mapper.FinPaymentRecordMapper;
import com.nexus.erp.finance.mapper.FinReceivableMapper;
import com.nexus.erp.sales.facade.SalesFacade;
import com.nexus.erp.security.datascope.DataScopeHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FinLedgerService {

    private final FinReceivableMapper receivableMapper;
    private final FinPayableMapper payableMapper;
    private final FinPaymentRecordMapper paymentRecordMapper;
    private final SalesFacade salesFacade;
    private final SegmentIdGenerator idGenerator;

    public PageResult<FinReceivable> pageReceivables(PageQuery query, Long customerId, Long soId,
                                                     String status, Boolean overdueOnly, String keyword) {
        LambdaQueryWrapper<FinReceivable> wrapper = new LambdaQueryWrapper<>();
        if (customerId != null) {
            wrapper.eq(FinReceivable::getCustomerId, customerId);
        }
        if (soId != null) {
            wrapper.eq(FinReceivable::getSoId, soId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(FinReceivable::getStatus, status);
        }
        if (Boolean.TRUE.equals(overdueOnly)) {
            wrapper.in(FinReceivable::getStatus, List.of("UNPAID", "PARTIAL_PAID"))
                    .lt(FinReceivable::getDueDate, LocalDate.now());
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(FinReceivable::getArNo, keyword);
        }
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(FinReceivable::getId);
        return PageResult.of(receivableMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public PageResult<FinPayable> pagePayables(PageQuery query, Long supplierId, Long poId,
                                               String status, Boolean overdueOnly, String keyword) {
        LambdaQueryWrapper<FinPayable> wrapper = new LambdaQueryWrapper<>();
        if (supplierId != null) {
            wrapper.eq(FinPayable::getSupplierId, supplierId);
        }
        if (poId != null) {
            wrapper.eq(FinPayable::getPoId, poId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(FinPayable::getStatus, status);
        }
        if (Boolean.TRUE.equals(overdueOnly)) {
            wrapper.in(FinPayable::getStatus, List.of("UNPAID", "PARTIAL_PAID"))
                    .lt(FinPayable::getDueDate, LocalDate.now());
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(FinPayable::getApNo, keyword);
        }
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(FinPayable::getId);
        return PageResult.of(payableMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public PageResult<FinPaymentRecord> pagePayments(PageQuery query, String direction, String refType, Long refId) {
        LambdaQueryWrapper<FinPaymentRecord> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(direction)) {
            wrapper.eq(FinPaymentRecord::getDirection, direction);
        }
        if (StringUtils.hasText(refType)) {
            wrapper.eq(FinPaymentRecord::getRefType, refType);
        }
        if (refId != null) {
            wrapper.eq(FinPaymentRecord::getRefId, refId);
        }
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(FinPaymentRecord::getId);
        return PageResult.of(paymentRecordMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long registerReceipt(PaymentWriteOffRequest request) {
        FinReceivable ar = receivableMapper.selectById(request.getRefId());
        if (ar == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Receivable not found: " + request.getRefId());
        }
        if (!"UNPAID".equals(ar.getStatus()) && !"PARTIAL_PAID".equals(ar.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Receivable cannot accept receipt in status: " + ar.getStatus());
        }
        if (request.getAmount().compareTo(ar.getUnpaidAmount()) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    "Receipt amount exceeds unpaid balance: " + ar.getUnpaidAmount());
        }

        LocalDateTime paidAt = request.getPaidAt() != null ? request.getPaidAt() : LocalDateTime.now();
        FinPaymentRecord rec = new FinPaymentRecord();
        rec.setPaymentNo(idGenerator.nextCode("payment_no", "RC"));
        rec.setDirection("RECEIPT");
        rec.setRefType("AR");
        rec.setRefId(ar.getId());
        rec.setCounterpartyId(ar.getCustomerId());
        rec.setAmount(request.getAmount());
        rec.setPaymentMethod(StringUtils.hasText(request.getPaymentMethod()) ? request.getPaymentMethod() : "BANK_TRANSFER");
        rec.setPaidAt(paidAt);
        rec.setDeptId(UserContext.getDeptId() != null ? UserContext.getDeptId() : ar.getDeptId());
        rec.setOwnerId(UserContext.getUserId() != null ? UserContext.getUserId() : ar.getOwnerId());
        rec.setRemark(request.getRemark());
        rec.setCreatedBy(UserContext.getUserId());
        rec.setCreatedAt(LocalDateTime.now());
        paymentRecordMapper.insert(rec);

        ar.setReceivedAmount(ar.getReceivedAmount().add(request.getAmount()));
        ar.setUnpaidAmount(ar.getUnpaidAmount().subtract(request.getAmount()));
        ar.setLastPaidAt(paidAt);
        ar.setStatus(ar.getUnpaidAmount().compareTo(BigDecimal.ZERO) == 0 ? "PAID" : "PARTIAL_PAID");
        receivableMapper.updateById(ar);

        // If all receivables for this sales order are paid/cancelled, mark sales order COMPLETED
        if ("PAID".equals(ar.getStatus()) && ar.getSoId() != null) {
            Long openArCount = receivableMapper.selectCount(
                    new LambdaQueryWrapper<FinReceivable>()
                            .eq(FinReceivable::getSoId, ar.getSoId())
                            .in(FinReceivable::getStatus, List.of("UNPAID", "PARTIAL_PAID"))
            );
            if (openArCount == null || openArCount == 0) {
                salesFacade.markOrderCompletedIfShipped(ar.getSoId());
            }
        }
        return rec.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long registerPayment(PaymentWriteOffRequest request) {
        FinPayable ap = payableMapper.selectById(request.getRefId());
        if (ap == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Payable not found: " + request.getRefId());
        }
        if (!"UNPAID".equals(ap.getStatus()) && !"PARTIAL_PAID".equals(ap.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Payable cannot accept payment in status: " + ap.getStatus());
        }
        if (request.getAmount().compareTo(ap.getUnpaidAmount()) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    "Payment amount exceeds unpaid balance: " + ap.getUnpaidAmount());
        }

        LocalDateTime paidAt = request.getPaidAt() != null ? request.getPaidAt() : LocalDateTime.now();
        FinPaymentRecord rec = new FinPaymentRecord();
        rec.setPaymentNo(idGenerator.nextCode("payment_no", "PM"));
        rec.setDirection("PAYMENT");
        rec.setRefType("AP");
        rec.setRefId(ap.getId());
        rec.setCounterpartyId(ap.getSupplierId());
        rec.setAmount(request.getAmount());
        rec.setPaymentMethod(StringUtils.hasText(request.getPaymentMethod()) ? request.getPaymentMethod() : "BANK_TRANSFER");
        rec.setPaidAt(paidAt);
        rec.setDeptId(UserContext.getDeptId() != null ? UserContext.getDeptId() : ap.getDeptId());
        rec.setOwnerId(UserContext.getUserId() != null ? UserContext.getUserId() : ap.getOwnerId());
        rec.setRemark(request.getRemark());
        rec.setCreatedBy(UserContext.getUserId());
        rec.setCreatedAt(LocalDateTime.now());
        paymentRecordMapper.insert(rec);

        ap.setPaidAmount(ap.getPaidAmount().add(request.getAmount()));
        ap.setUnpaidAmount(ap.getUnpaidAmount().subtract(request.getAmount()));
        ap.setLastPaidAt(paidAt);
        ap.setStatus(ap.getUnpaidAmount().compareTo(BigDecimal.ZERO) == 0 ? "PAID" : "PARTIAL_PAID");
        payableMapper.updateById(ap);
        return rec.getId();
    }
}
