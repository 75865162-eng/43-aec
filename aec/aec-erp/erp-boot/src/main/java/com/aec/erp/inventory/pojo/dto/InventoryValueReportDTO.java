package com.aec.erp.inventory.pojo.dto;


import com.aecob.common.pojo.entity.BasePageQuery;

import io.swagger.annotations.ApiModel;
import lombok.Data;
import lombok.EqualsAndHashCode;
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel(value="InventoryValueReportDTO对象", description="查询库存货值")
public class InventoryValueReportDTO extends BasePageQuery{
	String sku ;
	String byday;
	String warehouseid;
	String isAvgPrice;
}
