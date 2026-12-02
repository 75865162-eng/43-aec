package com.aec.amazon.adv.sp.dao;

import java.util.List;
import java.util.Map;

import com.aec.amazon.adv.sp.pojo.AmzAdvReportCompaigns;
import com.aec.amazon.adv.sp.pojo.AmzAdvReportCompaignsAttributed;
import com.aec.amazon.adv.sp.pojo.AmzAdvReportCompaignsAttributedSame;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvReportCompaignsMapper extends BaseMapper<AmzAdvReportCompaigns>{

	void insertBatch(List<AmzAdvReportCompaigns> list);
	List<Map<String,Object>> getCampaigns(Map<String, Object> param);
	void insertBatchAttributed(List<AmzAdvReportCompaignsAttributed> listAttributed);
	void insertBatchAttributedSame(List<AmzAdvReportCompaignsAttributedSame> listAttributedSame);
}