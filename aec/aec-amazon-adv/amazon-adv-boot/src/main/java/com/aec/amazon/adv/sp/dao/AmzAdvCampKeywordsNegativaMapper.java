package com.aec.amazon.adv.sp.dao;

import java.util.List;
import java.util.Map;

import com.aec.amazon.adv.sp.pojo.AmzAdvCampKeywordsNegativa;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvCampKeywordsNegativaMapper extends BaseMapper<AmzAdvCampKeywordsNegativa>{
	int insertBatch(List<AmzAdvCampKeywordsNegativa> list);
	List<Map<String, Object>> getCampaignNegativaKeywordsList(Map<String, Object> map);
	
}