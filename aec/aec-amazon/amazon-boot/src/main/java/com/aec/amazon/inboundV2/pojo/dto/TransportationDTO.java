package com.aec.amazon.inboundV2.pojo.dto;

import com.aec.amazon.common.pojo.entity.QueryApiPageDTO;

import lombok.Data;
import lombok.EqualsAndHashCode;
@Data
@EqualsAndHashCode(callSuper = true)
public class TransportationDTO extends QueryApiPageDTO {
	String formid;
	String inboundPlanId;
	String placementOptionId;
	String transportationOptionId;
	String shipmentid;
	String transactionName;
}
