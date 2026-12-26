package com.nexus.erp.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class EquipmentSaveRequest {

    @NotNull(message = "workshopId is required")
    private Long workshopId;

    @NotNull(message = "lineId is required")
    private Long lineId;

    @NotBlank(message = "deviceCode is required")
    private String deviceCode;

    @NotBlank(message = "deviceName is required")
    private String deviceName;

    private String deviceType;
    private String model;
    private String status = "IDLE";
}
