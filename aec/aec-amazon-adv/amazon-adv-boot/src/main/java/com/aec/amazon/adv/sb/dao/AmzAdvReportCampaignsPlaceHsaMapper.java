package com.aec.amazon.adv.sb.dao;

import java.util.List;
import java.util.Map;

import com.aec.amazon.adv.sb.pojo.*;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvReportCampaignsPlaceHsaMapper extends BaseMapper<AmzAdvReportCampaignsPlaceHsa>{
	void insertBatch(List<AmzAdvReportCampaignsPlaceHsa> list);
	List<Map<String,Object>> getCampaignsPlaceHsa(Map<String, Object> param);
	void insertBatchVideo(List<AmzAdvReportCampaignsPlaceHsaVideo> listVideo);
	void insertBatchBrand(List<AmzAdvReportCampaignsPlaceHsaBrand> listBrand);
	void insertBatchAttributed(List<AmzAdvReportCampaignsPlaceHsaAttributedAll> listAttributed);
}