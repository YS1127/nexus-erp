package com.nexus.erp.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("md_equipment")
public class MdEquipment extends BaseEntity {

    private Long workshopId;
    private Long lineId;
    private String deviceCode;
    private String deviceName;
    private String deviceType;
    private String model;
    private String status;
}
