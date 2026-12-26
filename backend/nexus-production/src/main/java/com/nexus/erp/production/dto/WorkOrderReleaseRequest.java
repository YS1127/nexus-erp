package com.nexus.erp.production.dto;

import lombok.Data;

@Data
public class WorkOrderReleaseRequest {

    private Long workshopId;
    private Long lineId;
    private Long equipmentId;
}
