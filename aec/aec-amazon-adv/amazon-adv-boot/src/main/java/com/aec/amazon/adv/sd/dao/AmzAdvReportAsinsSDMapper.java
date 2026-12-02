package com.aec.amazon.adv.sd.dao;

import java.util.List;
import java.util.Map;

import com.aec.amazon.adv.sd.pojo.AmzAdvReportAsinsSD;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvReportAsinsSDMapper extends BaseMapper<AmzAdvReportAsinsSD>{

	void insertBatch(List<AmzAdvReportAsinsSD> list);

	List<Map<String, Object>> getAsins(Map<String, Object> param);
}