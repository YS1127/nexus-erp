package com.nexus.erp.production.service;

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
import com.nexus.erp.procurement.facade.ProcurementFacade;
import com.nexus.erp.production.dto.MrpResultVO;
import com.nexus.erp.production.dto.PlanDetailVO;
import com.nexus.erp.production.dto.PlanSaveRequest;
import com.nexus.erp.production.entity.ProdBom;
import com.nexus.erp.production.entity.ProdBomItem;
import com.nexus.erp.production.entity.ProdPlan;
import com.nexus.erp.production.entity.ProdPlanItem;
import com.nexus.erp.production.entity.ProdWorkOrder;
import com.nexus.erp.production.entity.ProdWorkOrderMaterial;
import com.nexus.erp.production.mapper.ProdPlanItemMapper;
import com.nexus.erp.production.mapper.ProdPlanMapper;
import com.nexus.erp.production.mapper.ProdWorkOrderMapper;
import com.nexus.erp.production.mapper.ProdWorkOrderMaterialMapper;
import com.nexus.erp.security.datascope.DataScopeHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ProdPlanService {

    private final ProdPlanMapper planMapper;
    private final ProdPlanItemMapper planItemMapper;
    private final ProdWorkOrderMapper workOrderMapper;
    private final ProdWorkOrderMaterialMapper workOrderMaterialMapper;
    private final ProdBomService bomService;
    private final InventoryFacade inventoryFacade;
    private final ProcurementFacade procurementFacade;
    private final SegmentIdGenerator idGenerator;

    public PageResult<ProdPlan> page(PageQuery query, String status, String keyword) {
        LambdaQueryWrapper<ProdPlan> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(status)) {
            wrapper.eq(ProdPlan::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(ProdPlan::getPlanNo, keyword);
        }
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(ProdPlan::getId);
        return PageResult.of(planMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public PlanDetailVO detail(Long id) {
        ProdPlan plan = getRequired(id);
        List<ProdPlanItem> items = planItemMapper.selectList(
                new LambdaQueryWrapper<ProdPlanItem>()
                        .eq(ProdPlanItem::getPlanId, id)
                        .orderByAsc(ProdPlanItem::getId)
        );
        return new PlanDetailVO(plan, items);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(PlanSaveRequest request) {
        ProdPlan plan = new ProdPlan();
        plan.setPlanNo(idGenerator.nextCode("plan_no", "PP"));
        plan.setSalesOrderId(request.getSalesOrderId());
        plan.setDeptId(UserContext.getDeptId());
        plan.setOwnerId(UserContext.getUserId());
        plan.setStartDate(request.getStartDate());
        plan.setDueDate(request.getDueDate());
        plan.setStatus("DRAFT");
        plan.setRemark(request.getRemark());
        planMapper.insert(plan);

        LocalDateTime now = LocalDateTime.now();
        for (PlanSaveRequest.LineItem line : request.getItems()) {
            inventoryFacade.getItemRequired(line.getProductItemId());
            ProdPlanItem item = new ProdPlanItem();
            item.setPlanId(plan.getId());
            item.setProductItemId(line.getProductItemId());
            item.setPlanQty(line.getPlanQty());
            item.setCompletedQty(BigDecimal.ZERO);
            item.setCreatedAt(now);
            planItemMapper.insert(item);
        }
        return plan.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        ProdPlan plan = getRequired(id);
        if (!"DRAFT".equals(plan.getStatus()) && !"REJECTED".equals(plan.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only DRAFT/REJECTED plan can be submitted");
        }
        plan.setStatus("PENDING_APPROVAL");
        planMapper.updateById(plan);
    }

    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id) {
        ProdPlan plan = getRequired(id);
        if (!"PENDING_APPROVAL".equals(plan.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only PENDING_APPROVAL plan can be approved");
        }
        plan.setStatus("APPROVED");
        plan.setApprovedBy(UserContext.getUserId());
        plan.setApprovedAt(LocalDateTime.now());
        planMapper.updateById(plan);
    }

    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, String remark) {
        ProdPlan plan = getRequired(id);
        if (!"PENDING_APPROVAL".equals(plan.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only PENDING_APPROVAL plan can be rejected");
        }
        plan.setStatus("REJECTED");
        if (StringUtils.hasText(remark)) {
            plan.setRemark(remark);
        }
        planMapper.updateById(plan);
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        ProdPlan plan = getRequired(id);
        if (!"DRAFT".equals(plan.getStatus()) && !"REJECTED".equals(plan.getStatus()) && !"APPROVED".equals(plan.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Plan cannot be cancelled in status: " + plan.getStatus());
        }
        plan.setStatus("CANCELLED");
        planMapper.updateById(plan);
    }

    /**
     * Releases an APPROVED plan and runs recursive multi-level BOM MRP explosion.
     * Generates parent/child work order drafts and MRP purchase order drafts grouped by default supplier.
     */
    @Transactional(rollbackFor = Exception.class)
    public MrpResultVO releaseAndRunMrp(Long id) {
        ProdPlan plan = getRequired(id);
        if (!"APPROVED".equals(plan.getStatus())) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "Only APPROVED plan can be released for MRP");
        }

        List<ProdPlanItem> planItems = planItemMapper.selectList(
                new LambdaQueryWrapper<ProdPlanItem>().eq(ProdPlanItem::getPlanId, id)
        );

        Map<Long, BigDecimal> virtualAvailable = new HashMap<>();
        Map<Long, BigDecimal> rawShortages = new LinkedHashMap<>();
        List<Long> createdWorkOrderIds = new ArrayList<>();

        for (ProdPlanItem planItem : planItems) {
            explode(plan, planItem.getProductItemId(), planItem.getPlanQty(), null,
                    virtualAvailable, rawShortages, createdWorkOrderIds);
        }

        // Group raw material shortages by defaultSupplierId to create MRP PO drafts
        Map<Long, List<ProcurementFacade.MrpOrderLine>> supplierLines = new LinkedHashMap<>();
        for (Map.Entry<Long, BigDecimal> entry : rawShortages.entrySet()) {
            InvItem raw = inventoryFacade.getItemRequired(entry.getKey());
            if (raw.getDefaultSupplierId() != null) {
                supplierLines.computeIfAbsent(raw.getDefaultSupplierId(), k -> new ArrayList<>())
                        .add(new ProcurementFacade.MrpOrderLine(raw.getId(), entry.getValue(), raw.getStandardCost()));
            }
        }

        List<Long> createdPoIds = new ArrayList<>();
        for (Map.Entry<Long, List<ProcurementFacade.MrpOrderLine>> entry : supplierLines.entrySet()) {
            Long poId = procurementFacade.createMrpDraftOrder(
                    entry.getKey(),
                    plan.getId(),
                    entry.getValue(),
                    "MRP 自动生成，来源生产计划:" + plan.getPlanNo()
            );
            createdPoIds.add(poId);
        }

        plan.setStatus("RELEASED");
        planMapper.updateById(plan);

        return new MrpResultVO(plan.getId(), createdWorkOrderIds, createdPoIds, rawShortages);
    }

    private void explode(ProdPlan plan,
                         Long itemId,
                         BigDecimal requiredQty,
                         Long parentWoId,
                         Map<Long, BigDecimal> virtualAvailable,
                         Map<Long, BigDecimal> rawShortages,
                         List<Long> createdWorkOrderIds) {
        BigDecimal avail = virtualAvailable.computeIfAbsent(itemId, inventoryFacade::getAvailableQty);
        BigDecimal consumed = avail.min(requiredQty);
        virtualAvailable.put(itemId, avail.subtract(consumed));
        BigDecimal netQty = requiredQty.subtract(consumed);
        if (netQty.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        InvItem item = inventoryFacade.getItemRequired(itemId);
        if ("RAW_MATERIAL".equals(item.getItemType())) {
            rawShortages.merge(itemId, netQty, BigDecimal::add);
            return;
        }

        ProdBom bom = bomService.findActiveDefaultBom(itemId);
        ProdWorkOrder wo = new ProdWorkOrder();
        wo.setWoNo(idGenerator.nextCode("wo_no", "WO"));
        wo.setPlanId(plan.getId());
        wo.setParentWoId(parentWoId);
        wo.setProductItemId(itemId);
        wo.setBomId(bom != null ? bom.getId() : null);
        wo.setDeptId(plan.getDeptId());
        wo.setOwnerId(plan.getOwnerId());
        wo.setPlanQty(netQty);
        wo.setQualifiedQty(BigDecimal.ZERO);
        wo.setScrapQty(BigDecimal.ZERO);
        wo.setStandardUnitCostSnapshot(item.getStandardCost());
        wo.setStatus("DRAFT");
        workOrderMapper.insert(wo);
        createdWorkOrderIds.add(wo.getId());

        if (bom == null) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        List<ProdBomItem> bomItems = bomService.listBomItems(bom.getId());
        for (ProdBomItem bomItem : bomItems) {
            BigDecimal multiplier = BigDecimal.ONE.add(bomItem.getScrapRate() != null ? bomItem.getScrapRate() : BigDecimal.ZERO);
            BigDecimal childQty = netQty.multiply(bomItem.getQtyPerUnit()).multiply(multiplier)
                    .setScale(0, RoundingMode.CEILING);

            InvItem mat = inventoryFacade.getItemRequired(bomItem.getMaterialItemId());
            ProdWorkOrderMaterial woMat = new ProdWorkOrderMaterial();
            woMat.setWoId(wo.getId());
            woMat.setMaterialItemId(mat.getId());
            woMat.setRequiredQty(childQty);
            woMat.setPickedQty(BigDecimal.ZERO);
            woMat.setUnitCostSnapshot(mat.getStandardCost());
            woMat.setCreatedAt(now);
            workOrderMaterialMapper.insert(woMat);

            explode(plan, mat.getId(), childQty, wo.getId(), virtualAvailable, rawShortages, createdWorkOrderIds);
        }
    }

    private ProdPlan getRequired(Long id) {
        ProdPlan plan = planMapper.selectById(id);
        if (plan == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Production plan not found: " + id);
        }
        return plan;
    }
}
