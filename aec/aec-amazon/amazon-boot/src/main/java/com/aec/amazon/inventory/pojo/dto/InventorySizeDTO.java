package com.aec.amazon.inventory.pojo.dto;

import com.aecob.common.pojo.entity.BasePageQuery;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class InventorySizeDTO extends BasePageQuery{
	String groupid;
	String marketplaceid;
	String search;
	String searchtype;
	String country;
	String sizetype;
	String isgtself;

}
