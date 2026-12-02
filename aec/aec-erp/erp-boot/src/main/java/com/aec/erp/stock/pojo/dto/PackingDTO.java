package com.aec.erp.stock.pojo.dto;

import com.aecob.common.pojo.entity.BasePageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;
@Data
@EqualsAndHashCode(callSuper = true)
public class PackingDTO extends BasePageQuery {
	String formid;
}
