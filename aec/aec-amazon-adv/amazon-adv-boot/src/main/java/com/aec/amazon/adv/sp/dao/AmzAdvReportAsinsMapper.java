package com.aec.amazon.adv.sp.dao;

import java.util.List;
import java.util.Map;

import com.aec.amazon.adv.sp.pojo.AmzAdvReportAsins;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvReportAsinsMapper extends BaseMapper<AmzAdvReportAsins>{
	void insertBatch(List<AmzAdvReportAsins> list);
	List<Map<String,Object>> getAsins(Map<String, Object> param);
}