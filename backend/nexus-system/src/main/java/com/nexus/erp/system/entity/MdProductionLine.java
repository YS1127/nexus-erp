package com.nexus.erp.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("md_production_line")
public class MdProductionLine extends BaseEntity {

    private Long workshopId;
    private String lineCode;
    private String lineName;
    private String status;
}
