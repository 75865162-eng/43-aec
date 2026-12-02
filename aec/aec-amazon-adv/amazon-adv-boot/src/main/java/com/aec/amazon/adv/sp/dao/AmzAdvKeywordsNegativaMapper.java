package com.aec.amazon.adv.sp.dao;

import java.util.List;
import java.util.Map;

import com.aec.amazon.adv.sp.pojo.AmzAdvKeywordsNegativa;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvKeywordsNegativaMapper extends BaseMapper<AmzAdvKeywordsNegativa>{
	int insertBatch(List<AmzAdvKeywordsNegativa> list);
	List<Map<String, Object>> getNegativaKeywordsList(Map<String, Object> map);
}