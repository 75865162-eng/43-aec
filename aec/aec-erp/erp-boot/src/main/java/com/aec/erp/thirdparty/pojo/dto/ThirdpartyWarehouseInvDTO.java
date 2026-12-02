package com.aec.erp.thirdparty.pojo.dto;

import com.aecob.common.pojo.entity.BasePageQuery;
import lombok.Data;

@Data
public class ThirdpartyWarehouseInvDTO extends BasePageQuery {
    String api;
    String action;
    String shopid;
    String houseid;
    String source_platform;
    String sku;
    String createdStartTime;
    String createdEndTime;
}
