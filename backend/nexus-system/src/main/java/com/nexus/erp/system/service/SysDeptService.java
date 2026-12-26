package com.nexus.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.system.dto.DeptSaveRequest;
import com.nexus.erp.system.dto.DeptTreeVO;
import com.nexus.erp.system.entity.SysDept;
import com.nexus.erp.system.mapper.SysDeptMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SysDeptService {

    private final SysDeptMapper deptMapper;

    public List<DeptTreeVO> listTree() {
        List<SysDept> all = deptMapper.selectList(
                new LambdaQueryWrapper<SysDept>()
                        .orderByAsc(SysDept::getSortOrder, SysDept::getId)
        );
        Map<Long, DeptTreeVO> map = new LinkedHashMap<>();
        for (SysDept dept : all) {
            DeptTreeVO vo = new DeptTreeVO();
            vo.setId(dept.getId());
            vo.setParentId(dept.getParentId());
            vo.setAncestors(dept.getAncestors());
            vo.setDeptName(dept.getDeptName());
            vo.setSortOrder(dept.getSortOrder());
            vo.setStatus(dept.getStatus());
            map.put(dept.getId(), vo);
        }

        List<DeptTreeVO> roots = new ArrayList<>();
        for (DeptTreeVO vo : map.values()) {
            DeptTreeVO parent = map.get(vo.getParentId());
            if (parent != null) {
                parent.getChildren().add(vo);
            } else {
                roots.add(vo);
            }
        }
        return roots;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(DeptSaveRequest request) {
        Long parentId = request.getParentId() != null ? request.getParentId() : 0L;
        String ancestors = "0";
        if (parentId > 0) {
            SysDept parent = deptMapper.selectById(parentId);
            if (parent == null) {
                throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Parent department not found");
            }
            ancestors = parent.getAncestors() + "," + parent.getId();
        }
        SysDept dept = new SysDept();
        dept.setParentId(parentId);
        dept.setAncestors(ancestors);
        dept.setDeptName(request.getDeptName());
        dept.setSortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0);
        dept.setStatus(request.getStatus() != null ? request.getStatus() : "ACTIVE");
        deptMapper.insert(dept);
        return dept.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, DeptSaveRequest request) {
        SysDept existing = deptMapper.selectById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "Department not found");
        }
        existing.setDeptName(request.getDeptName());
        if (request.getSortOrder() != null) {
            existing.setSortOrder(request.getSortOrder());
        }
        if (request.getStatus() != null) {
            existing.setStatus(request.getStatus());
        }
        deptMapper.updateById(existing);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Long childCount = deptMapper.selectCount(
                new LambdaQueryWrapper<SysDept>().eq(SysDept::getParentId, id)
        );
        if (childCount != null && childCount > 0) {
            throw new BizException(ErrorCode.CONFLICT, "Cannot delete department with child departments");
        }
        deptMapper.deleteById(id);
    }
}
