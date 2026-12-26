package com.nexus.erp.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("md_workshop")
public class MdWorkshop extends BaseEntity {

    private String workshopCode;
    private String workshopName;
    private Long managerId;
    private String status;
}
