package com.aec.amazon.adv.sp.pojo;

import java.math.BigInteger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.aec.amazon.adv.common.pojo.JsonBigIntergeSerializer;

import lombok.Data;


@Data
@Entity
@Table(name="t_amz_adv_campaign_budget_rule")
public class AmzAdvCampaignBudgetRule {
	
	@Id
	@Column(name="rule_id")
    private String ruleId;
	
	@Id
	@Column(name="campaignid")
	@JsonSerialize(using = JsonBigIntergeSerializer.class)
    private BigInteger campaignid;
	
	@Column(name="profileid")
	@JsonSerialize(using = JsonBigIntergeSerializer.class)
    private BigInteger profileid;

}
