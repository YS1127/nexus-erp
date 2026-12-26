package com.nexus.erp.production.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.context.UserContext;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.common.id.SegmentIdGenerator;
import com.nexus.erp.inventory.facade.InventoryFacade;
import com.nexus.erp.production.dto.ExceptionReportRequest;
import com.nexus.erp.production.dto.ProcessLogRequest;
import com.nexus.erp.production.dto.QcInspectRequest;
import com.nexus.erp.production.dto.WorkOrderDetailVO;
import com.nexus.erp.production.dto.WorkOrderReleaseRequest;
import com.nexus.erp.production.entity.ProdException;
import com.nexus.erp.production.entity.ProdPlan;
import com.nexus.erp.production.entity.ProdProcessLog;
import com.nexus.erp.production.entity.ProdQcRecord;
import com.nexus.erp.production.entity.ProdWorkOrder;
import com.nexus.erp.production.entity.ProdWorkOrderMaterial;
import com.nexus.erp.production.mapper.ProdExceptionMapper;
import com.nexus.erp.production.mapper.ProdPlanMapper;
import com.nexus.erp.production.mapper.ProdProcessLogMapper;
import com.nexus.erp.production.mapper.ProdQcRecordMapper;
import com.nexus.erp.production.mapper.ProdWorkOrderMapper;
import com.nexus.erp.production.mapper.ProdWorkOrderMaterialMapper;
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
public class ProdWorkOrderService {

    private final ProdWorkOrderMapper workOrderMapper;
    private final ProdWorkOrderMaterialMapper materialMapper;
    private final ProdProcessLogMapper processLogMapper;
    private final ProdExceptionMapper exceptionMapper;
    private final ProdQcRecordMapper qcRecordMapper;
    private final ProdPlanMapper planMapper;
    private final InventoryFacade inventoryFacade;
    private final SegmentIdGenerator idGenerator;

    public PageResult<ProdWorkOrder> page(PageQuery query, Long planId, String status, String keyword) {
        LambdaQueryWrapper<ProdWorkOrder> wrapper = new LambdaQueryWrapper<>();
        if (planId != null) {
            wrapper.eq(ProdWorkOrder::getPlanId, planId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(ProdWorkOrder::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(ProdWorkOrder::getWoNo, keyword);
        }
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(ProdWorkOrder::getId);
        return PageResult.of(workOrderMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public WorkOrderDetailVO detail(Long id) {
        ProdWorkOrder wo = getRequired(id);
        List<ProdWorkOrderMaterial> materials = materialMapper.selectList(
                new LambdaQueryWrapper<ProdWorkOrderMaterial>().eq(ProdWorkOrderMaterial::getWoId, id)
        );
        List<ProdProcessLog> logs = processLogMapper.selectList(
                new LambdaQueryWrapper<ProdProcessLog>().eq(ProdProcessLog::getWoId, id).orderByDesc(ProdProcessLog::getId)
        );
        List<ProdException> exceptions = exceptionMapper.selectList(
                new LambdaQueryWrapper<ProdException>().eq(ProdException::getWoId, id).orderByDesc(ProdException::getId)
        );
        List<ProdQcRecord> qcRecords = qcRecordMapper.selectList(
                new LambdaQueryWrapper<ProdQcRecord>().eq(ProdQcRecord::getWoId, id).orderByDesc(ProdQcRecord::getId)
        );
        return new WorkOrderDetailVO(wo, materials, logs, exceptions, qcRecords);
    }

    @Transactional(rollbackFor = Exception.class)
    public void release(Long id, WorkOrderReleaseRequest request) {
        ProdWorkOrder wo = getRequired(id);
        if (!"DRAFT".equals(wo.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only DRAFT work order can be released");
        }
        if (request != null) {
            wo.setWorkshopId(request.getWorkshopId());
            wo.setLineId(request.getLineId());
            wo.setEquipmentId(request.getEquipmentId());
        }
        wo.setStatus("RELEASED");
        workOrderMapper.updateById(wo);
    }

    /**
     * Picks all required direct materials from available stock and starts the work order.
     * If a child semi-finished work order has not completed yet, available stock will be insufficient
     * and the transaction rolls back with INSUFFICIENT_STOCK.
     */
    @Transactional(rollbackFor = Exception.class)
    public void startAndPickMaterials(Long id) {
        ProdWorkOrder wo = getRequired(id);
        if (!"RELEASED".equals(wo.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only RELEASED work order can pick materials and start");
        }
        List<ProdWorkOrderMaterial> materials = materialMapper.selectList(
                new LambdaQueryWrapper<ProdWorkOrderMaterial>().eq(ProdWorkOrderMaterial::getWoId, id)
        );
        for (ProdWorkOrderMaterial mat : materials) {
            BigDecimal toPick = mat.getRequiredQty().subtract(mat.getPickedQty());
            if (toPick.compareTo(BigDecimal.ZERO) > 0) {
                inventoryFacade.outboundAvailable(
                        mat.getMaterialItemId(),
                        toPick,
                        "PROD_PICK",
                        "WORK_ORDER",
                        wo.getId(),
                        wo.getWoNo(),
                        "工单领料:" + wo.getWoNo()
                );
                mat.setPickedQty(mat.getRequiredQty());
                materialMapper.updateById(mat);
            }
        }
        wo.setStatus("IN_PROGRESS");
        wo.setStartedAt(LocalDateTime.now());
        workOrderMapper.updateById(wo);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long logProcess(Long id, ProcessLogRequest request) {
        ProdWorkOrder wo = getRequired(id);
        if (!"IN_PROGRESS".equals(wo.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only IN_PROGRESS work order can log process");
        }
        LocalDateTime now = LocalDateTime.now();
        ProdProcessLog logEntry = new ProdProcessLog();
        logEntry.setWoId(id);
        logEntry.setStageName(request.getStageName());
        logEntry.setOperatorId(UserContext.getUserId());
        logEntry.setOutputQty(request.getOutputQty() != null ? request.getOutputQty() : BigDecimal.ZERO);
        logEntry.setRemark(request.getRemark());
        logEntry.setLoggedAt(now);
        logEntry.setCreatedAt(now);
        processLogMapper.insert(logEntry);
        return logEntry.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long reportException(Long id, ExceptionReportRequest request) {
        ProdWorkOrder wo = getRequired(id);
        if (!"IN_PROGRESS".equals(wo.getStatus()) && !"PAUSED".equals(wo.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Exceptions can only be reported on IN_PROGRESS or PAUSED work orders");
        }
        ProdException ex = new ProdException();
        ex.setWoId(id);
        ex.setEquipmentId(request.getEquipmentId() != null ? request.getEquipmentId() : wo.getEquipmentId());
        ex.setSeverity(StringUtils.hasText(request.getSeverity()) ? request.getSeverity() : "WARN");
        ex.setExceptionType(request.getExceptionType());
        ex.setDescription(request.getDescription());
        ex.setStatus("OPEN");
        ex.setCreatedBy(UserContext.getUserId());
        ex.setCreatedAt(LocalDateTime.now());
        exceptionMapper.insert(ex);

        if ((request.isPauseWorkOrder() || "CRITICAL".equalsIgnoreCase(ex.getSeverity()))
                && "IN_PROGRESS".equals(wo.getStatus())) {
            wo.setStatus("PAUSED");
            workOrderMapper.updateById(wo);
        }
        return ex.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void resolveException(Long woId, Long exceptionId, String resolutionNote) {
        ProdWorkOrder wo = getRequired(woId);
        ProdException ex = exceptionMapper.selectById(exceptionId);
        if (ex == null || !woId.equals(ex.getWoId())) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Production exception not found");
        }
        if (!"OPEN".equals(ex.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Exception is already resolved");
        }
        ex.setStatus("RESOLVED");
        ex.setResolvedBy(UserContext.getUserId());
        ex.setResolvedAt(LocalDateTime.now());
        ex.setResolutionNote(resolutionNote);
        exceptionMapper.updateById(ex);

        // Resume WO if paused and no remaining OPEN exceptions
        if ("PAUSED".equals(wo.getStatus())) {
            Long openCount = exceptionMapper.selectCount(
                    new LambdaQueryWrapper<ProdException>()
                            .eq(ProdException::getWoId, woId)
                            .eq(ProdException::getStatus, "OPEN")
            );
            if (openCount == null || openCount == 0) {
                wo.setStatus("IN_PROGRESS");
                workOrderMapper.updateById(wo);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void reportComplete(Long id) {
        ProdWorkOrder wo = getRequired(id);
        if (!"IN_PROGRESS".equals(wo.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only IN_PROGRESS work order can report completion");
        }
        wo.setStatus("QC_PENDING");
        workOrderMapper.updateById(wo);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long qcInspect(Long id, QcInspectRequest request) {
        ProdWorkOrder wo = getRequired(id);
        if (!"QC_PENDING".equals(wo.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only QC_PENDING work order can undergo QC");
        }
        BigDecimal sum = request.getQualifiedQty().add(request.getScrapQty());
        if (sum.compareTo(request.getInspectedQty()) != 0) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "qualifiedQty + scrapQty must equal inspectedQty");
        }

        LocalDateTime now = LocalDateTime.now();
        ProdQcRecord qc = new ProdQcRecord();
        qc.setQcNo(idGenerator.nextCode("qc_no", "QC"));
        qc.setWoId(id);
        qc.setInspectorId(UserContext.getUserId());
        qc.setInspectedQty(request.getInspectedQty());
        qc.setQualifiedQty(request.getQualifiedQty());
        qc.setScrapQty(request.getScrapQty());
        qc.setDefectReason(request.getDefectReason());
        qc.setInspectedAt(now);
        qc.setCreatedAt(now);
        qcRecordMapper.insert(qc);

        // Only qualified goods enter inventory; scrap is recorded but not put into stock
        if (request.getQualifiedQty().compareTo(BigDecimal.ZERO) > 0) {
            inventoryFacade.inbound(
                    wo.getProductItemId(),
                    request.getQualifiedQty(),
                    "PROD_IN",
                    wo.getStandardUnitCostSnapshot(),
                    "WORK_ORDER",
                    wo.getId(),
                    wo.getWoNo(),
                    "生产质检入库 QC:" + qc.getQcNo()
            );
        }

        wo.setQualifiedQty(wo.getQualifiedQty().add(request.getQualifiedQty()));
        wo.setScrapQty(wo.getScrapQty().add(request.getScrapQty()));
        wo.setStatus("COMPLETED");
        wo.setCompletedAt(now);
        workOrderMapper.updateById(wo);

        // If all WOs under the plan are completed, mark the plan COMPLETED
        if (wo.getPlanId() != null) {
            Long unfinished = workOrderMapper.selectCount(
                    new LambdaQueryWrapper<ProdWorkOrder>()
                            .eq(ProdWorkOrder::getPlanId, wo.getPlanId())
                            .notIn(ProdWorkOrder::getStatus, List.of("COMPLETED", "CANCELLED"))
            );
            if (unfinished == null || unfinished == 0) {
                ProdPlan plan = planMapper.selectById(wo.getPlanId());
                if (plan != null && "RELEASED".equals(plan.getStatus())) {
                    plan.setStatus("COMPLETED");
                    planMapper.updateById(plan);
                }
            }
        }
        return qc.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        ProdWorkOrder wo = getRequired(id);
        if (!"DRAFT".equals(wo.getStatus()) && !"RELEASED".equals(wo.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Only DRAFT/RELEASED work order can be cancelled before picking materials");
        }
        wo.setStatus("CANCELLED");
        workOrderMapper.updateById(wo);
    }

    private ProdWorkOrder getRequired(Long id) {
        ProdWorkOrder wo = workOrderMapper.selectById(id);
        if (wo == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Work order not found: " + id);
        }
        return wo;
    }
}
