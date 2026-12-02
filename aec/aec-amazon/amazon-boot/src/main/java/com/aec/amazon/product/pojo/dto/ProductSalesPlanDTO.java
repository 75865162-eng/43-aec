package com.aec.amazon.product.pojo.dto;

import com.aecob.common.pojo.entity.BasePageQuery;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ProductSalesPlanDTO extends BasePageQuery {
  String groupid;
  String warehouseid;
}
