package com.aec.amazon.adv.sb.dao;

import java.util.List;
import java.util.Map;

import com.aec.amazon.adv.sb.pojo.*;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvReportCampaignsHsaMapper extends BaseMapper<AmzAdvReportCampaignsHsa>{
	void insertBatch(List<AmzAdvReportCampaignsHsa> list);
	void insertBatchBrand(List<AmzAdvReportCampaignsHsaBrand> list);
	void insertBatchVideo(List<AmzAdvReportCampaignsHsaVideo> list);
	void insertBatchAttributed(List<AmzAdvReportCampaignsHsaAttributedAll> listAttributed);
	
	List<Map<String,Object>> getCampaignsHsa(Map<String, Object> param);
}