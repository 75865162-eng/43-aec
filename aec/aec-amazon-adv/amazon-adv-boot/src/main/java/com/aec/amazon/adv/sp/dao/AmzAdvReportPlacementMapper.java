package com.aec.amazon.adv.sp.dao;

import com.aec.amazon.adv.sp.pojo.AmzAdvReportPlacement;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvReportPlacementMapper extends BaseMapper<AmzAdvReportPlacement>{
	   int myinsert(String name);
	   AmzAdvReportPlacement selectByPlacement(String name);
}