package com.nexus.erp.production.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexus.erp.common.api.PageQuery;
import com.nexus.erp.common.api.PageResult;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.inventory.entity.InvItem;
import com.nexus.erp.inventory.facade.InventoryFacade;
import com.nexus.erp.production.dto.BomDetailVO;
import com.nexus.erp.production.dto.BomSaveRequest;
import com.nexus.erp.production.dto.BomTreeNodeVO;
import com.nexus.erp.production.entity.ProdBom;
import com.nexus.erp.production.entity.ProdBomItem;
import com.nexus.erp.production.mapper.ProdBomItemMapper;
import com.nexus.erp.production.mapper.ProdBomMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ProdBomService {

    private final ProdBomMapper bomMapper;
    private final ProdBomItemMapper bomItemMapper;
    private final InventoryFacade inventoryFacade;

    public PageResult<ProdBom> page(PageQuery query, Long productItemId, String keyword, String status) {
        LambdaQueryWrapper<ProdBom> wrapper = new LambdaQueryWrapper<>();
        if (productItemId != null) {
            wrapper.eq(ProdBom::getProductItemId, productItemId);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(ProdBom::getBomCode, keyword);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(ProdBom::getStatus, status);
        }
        wrapper.orderByDesc(ProdBom::getId);
        return PageResult.of(bomMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    public BomDetailVO detail(Long id) {
        ProdBom bom = getRequired(id);
        List<ProdBomItem> items = bomItemMapper.selectList(
                new LambdaQueryWrapper<ProdBomItem>()
                        .eq(ProdBomItem::getBomId, id)
                        .orderByAsc(ProdBomItem::getSortOrder, ProdBomItem::getId)
        );
        return new BomDetailVO(bom, items);
    }

    public ProdBom findActiveDefaultBom(Long productItemId) {
        return bomMapper.selectOne(
                new LambdaQueryWrapper<ProdBom>()
                        .eq(ProdBom::getProductItemId, productItemId)
                        .eq(ProdBom::getIsDefault, 1)
                        .eq(ProdBom::getStatus, "ACTIVE")
                        .last("LIMIT 1")
        );
    }

    public List<ProdBomItem> listBomItems(Long bomId) {
        return bomItemMapper.selectList(
                new LambdaQueryWrapper<ProdBomItem>()
                        .eq(ProdBomItem::getBomId, bomId)
                        .orderByAsc(ProdBomItem::getSortOrder, ProdBomItem::getId)
        );
    }

    public BomTreeNodeVO buildTree(Long productItemId) {
        InvItem rootItem = inventoryFacade.getItemRequired(productItemId);
        BomTreeNodeVO root = toTreeNode(rootItem, BigDecimal.ONE, BigDecimal.ZERO, 0);
        populateChildren(root, new HashSet<>(Set.of(productItemId)));
        return root;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(BomSaveRequest request) {
        InvItem product = inventoryFacade.getItemRequired(request.getProductItemId());
        if ("RAW_MATERIAL".equals(product.getItemType())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "RAW_MATERIAL cannot have a BOM");
        }
        Long exists = bomMapper.selectCount(
                new LambdaQueryWrapper<ProdBom>().eq(ProdBom::getBomCode, request.getBomCode())
        );
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.DUPLICATE_RESOURCE, "BOM code already exists");
        }

        List<Long> childIds = request.getItems().stream().map(BomSaveRequest.LineItem::getMaterialItemId).toList();
        detectCycle(request.getProductItemId(), childIds, null);

        boolean isDefault = !Boolean.FALSE.equals(request.getIsDefault());
        if (isDefault) {
            clearDefaultFlag(request.getProductItemId(), null);
        }

        ProdBom bom = new ProdBom();
        bom.setBomCode(request.getBomCode());
        bom.setProductItemId(request.getProductItemId());
        bom.setVersionNo(StringUtils.hasText(request.getVersionNo()) ? request.getVersionNo() : "V1.0");
        bom.setIsDefault(isDefault ? 1 : 0);
        bom.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : "ACTIVE");
        bom.setRemark(request.getRemark());
        bomMapper.insert(bom);

        insertBomItems(bom.getId(), request.getItems());
        return bom.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, BomSaveRequest request) {
        ProdBom bom = getRequired(id);
        List<Long> childIds = request.getItems().stream().map(BomSaveRequest.LineItem::getMaterialItemId).toList();
        detectCycle(bom.getProductItemId(), childIds, id);

        boolean isDefault = !Boolean.FALSE.equals(request.getIsDefault());
        if (isDefault) {
            clearDefaultFlag(bom.getProductItemId(), id);
        }

        if (StringUtils.hasText(request.getVersionNo())) {
            bom.setVersionNo(request.getVersionNo());
        }
        bom.setIsDefault(isDefault ? 1 : 0);
        if (StringUtils.hasText(request.getStatus())) {
            bom.setStatus(request.getStatus());
        }
        bom.setRemark(request.getRemark());
        bomMapper.updateById(bom);

        bomItemMapper.delete(new LambdaQueryWrapper<ProdBomItem>().eq(ProdBomItem::getBomId, id));
        insertBomItems(id, request.getItems());
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        bomMapper.deleteById(id);
        bomItemMapper.delete(new LambdaQueryWrapper<ProdBomItem>().eq(ProdBomItem::getBomId, id));
    }

    /**
     * DFS cycle detection: ensures that adding edges (productItemId -> childItemId)
     * never creates a directed cycle back to productItemId.
     */
    private void detectCycle(Long productItemId, List<Long> directChildren, Long excludeBomId) {
        for (Long childId : directChildren) {
            if (productItemId.equals(childId)) {
                throw new BizException(ErrorCode.BOM_CYCLE_DETECTED,
                        "BOM cycle detected: item " + productItemId + " references itself");
            }
            if (canReach(childId, productItemId, new HashSet<>(), excludeBomId)) {
                throw new BizException(ErrorCode.BOM_CYCLE_DETECTED,
                        "BOM cycle detected between item " + productItemId + " and item " + childId);
            }
        }
    }

    private boolean canReach(Long currentItemId, Long targetItemId, Set<Long> visited, Long excludeBomId) {
        if (!visited.add(currentItemId)) {
            return false;
        }
        LambdaQueryWrapper<ProdBom> bomQuery = new LambdaQueryWrapper<ProdBom>()
                .eq(ProdBom::getProductItemId, currentItemId)
                .eq(ProdBom::getStatus, "ACTIVE");
        if (excludeBomId != null) {
            bomQuery.ne(ProdBom::getId, excludeBomId);
        }
        List<ProdBom> boms = bomMapper.selectList(bomQuery);
        for (ProdBom bom : boms) {
            List<ProdBomItem> items = listBomItems(bom.getId());
            for (ProdBomItem item : items) {
                if (targetItemId.equals(item.getMaterialItemId())) {
                    return true;
                }
                if (canReach(item.getMaterialItemId(), targetItemId, visited, excludeBomId)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void populateChildren(BomTreeNodeVO node, Set<Long> path) {
        ProdBom bom = findActiveDefaultBom(node.getItemId());
        if (bom == null) {
            return;
        }
        for (ProdBomItem item : listBomItems(bom.getId())) {
            if (path.contains(item.getMaterialItemId())) {
                continue;
            }
            InvItem childItem = inventoryFacade.getItemRequired(item.getMaterialItemId());
            BomTreeNodeVO childNode = toTreeNode(childItem, item.getQtyPerUnit(), item.getScrapRate(), node.getLevel() + 1);
            node.getChildren().add(childNode);

            Set<Long> nextPath = new HashSet<>(path);
            nextPath.add(childItem.getId());
            populateChildren(childNode, nextPath);
        }
    }

    private BomTreeNodeVO toTreeNode(InvItem item, BigDecimal qtyPerUnit, BigDecimal scrapRate, int level) {
        BomTreeNodeVO vo = new BomTreeNodeVO();
        vo.setItemId(item.getId());
        vo.setItemCode(item.getItemCode());
        vo.setItemName(item.getItemName());
        vo.setItemType(item.getItemType());
        vo.setUnit(item.getUnit());
        vo.setQtyPerUnit(qtyPerUnit);
        vo.setScrapRate(scrapRate);
        vo.setLevel(level);
        return vo;
    }

    private void clearDefaultFlag(Long productItemId, Long excludeBomId) {
        LambdaQueryWrapper<ProdBom> wrapper = new LambdaQueryWrapper<ProdBom>()
                .eq(ProdBom::getProductItemId, productItemId)
                .eq(ProdBom::getIsDefault, 1);
        if (excludeBomId != null) {
            wrapper.ne(ProdBom::getId, excludeBomId);
        }
        List<ProdBom> existing = bomMapper.selectList(wrapper);
        for (ProdBom b : existing) {
            b.setIsDefault(0);
            bomMapper.updateById(b);
        }
    }

    private void insertBomItems(Long bomId, List<BomSaveRequest.LineItem> lines) {
        LocalDateTime now = LocalDateTime.now();
        int idx = 1;
        for (BomSaveRequest.LineItem line : lines) {
            inventoryFacade.getItemRequired(line.getMaterialItemId());
            ProdBomItem item = new ProdBomItem();
            item.setBomId(bomId);
            item.setMaterialItemId(line.getMaterialItemId());
            item.setQtyPerUnit(line.getQtyPerUnit());
            item.setScrapRate(line.getScrapRate() != null ? line.getScrapRate() : BigDecimal.ZERO);
            item.setSortOrder(line.getSortOrder() != null ? line.getSortOrder() : idx++);
            item.setCreatedAt(now);
            bomItemMapper.insert(item);
        }
    }

    private ProdBom getRequired(Long id) {
        ProdBom bom = bomMapper.selectById(id);
        if (bom == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "BOM not found: " + id);
        }
        return bom;
    }
}
