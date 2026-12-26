package com.nexus.erp.system.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class DeptTreeVO {

    private Long id;
    private Long parentId;
    private String ancestors;
    private String deptName;
    private Integer sortOrder;
    private String status;
    private List<DeptTreeVO> children = new ArrayList<>();
}
