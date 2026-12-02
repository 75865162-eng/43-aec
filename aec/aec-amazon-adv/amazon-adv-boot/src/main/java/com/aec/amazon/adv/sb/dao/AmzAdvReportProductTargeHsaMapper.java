package com.aec.amazon.adv.sb.dao;

import java.util.List;
import java.util.Map;

import com.aec.amazon.adv.sb.pojo.*;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvReportProductTargeHsaMapper extends BaseMapper<AmzAdvReportProductTargetsHsa>{
	void insertBatch(List<AmzAdvReportProductTargetsHsa> list);
	
	List<Map<String,Object>> getTargetHsaReport(Map<String, Object> param);

	void insertBatchAttributed(List<AmzAdvReportProductTargetsHsaAttributedAll> listAttributed);

	void insertBatchVideo(List<AmzAdvReportProductTargetsHsaVideo> listVideo);

	void insertBatchBrand(List<AmzAdvReportProductTargetsHsaBrand> listBrand);
}