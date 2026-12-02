package com.aec.amazon.inboundV2.pojo.dto;

import com.aec.amazon.common.pojo.entity.QueryApiPageDTO;

import lombok.Data;
import lombok.EqualsAndHashCode;
@Data
@EqualsAndHashCode(callSuper = true)
public class PackingDTO extends QueryApiPageDTO {
	String formid;
	String packingOptionId;
	String packingGroupId;
	String shipmentid;
	String arecase;
}
