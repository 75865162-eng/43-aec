package com.aec.amazon.adv.sp.dao;

import java.util.List;

import com.aec.amazon.adv.sp.pojo.AmzAdvReportProductTargets;
import com.aec.amazon.adv.sp.pojo.AmzAdvReportProductTargetsAttributed;
import com.aec.amazon.adv.sp.pojo.AmzAdvReportProductTargetsAttributedSame;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvReportProductTargeMapper extends BaseMapper<AmzAdvReportProductTargets>{
	void insertBatch(List<AmzAdvReportProductTargets> list);

	void insertBatchAttributed(List<AmzAdvReportProductTargetsAttributed> listAttributed);

	void insertBatchAttributedSame(List<AmzAdvReportProductTargetsAttributedSame> listAttributedSame);
}