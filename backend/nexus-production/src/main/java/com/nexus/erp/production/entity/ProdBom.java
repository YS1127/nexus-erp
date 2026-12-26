package com.nexus.erp.production.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexus.erp.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("prod_bom")
public class ProdBom extends BaseEntity {

    private String bomCode;
    private Long productItemId;
    private String versionNo;
    private Integer isDefault;
    private String status;
    private String remark;
}
