package com.nexus.erp.production.dto;

import com.nexus.erp.production.entity.ProdException;
import com.nexus.erp.production.entity.ProdProcessLog;
import com.nexus.erp.production.entity.ProdQcRecord;
import com.nexus.erp.production.entity.ProdWorkOrder;
import com.nexus.erp.production.entity.ProdWorkOrderMaterial;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkOrderDetailVO {

    private ProdWorkOrder workOrder;
    private List<ProdWorkOrderMaterial> materials;
    private List<ProdProcessLog> processLogs;
    private List<ProdException> exceptions;
    private List<ProdQcRecord> qcRecords;
}
