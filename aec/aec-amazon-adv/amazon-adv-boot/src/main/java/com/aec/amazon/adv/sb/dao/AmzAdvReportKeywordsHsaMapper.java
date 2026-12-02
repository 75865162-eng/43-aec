package com.aec.amazon.adv.sb.dao;

import java.util.List;
import java.util.Map;

import com.aec.amazon.adv.sb.pojo.*;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvReportKeywordsHsaMapper extends BaseMapper<AmzAdvReportKeywordsHsa>{
	void insertBatch(List<AmzAdvReportKeywordsHsa> list);
	List<Map<String,Object>> getKeywordsHsa(Map<String, Object> param);
	void insertBatchVideo(List<AmzAdvReportKeywordsHsaVideo> listVideo);
	void insertBatchBrand(List<AmzAdvReportKeywordsHsaBrand> listBrand);
	void insertBatchAttributed(List<AmzAdvReportKeywordsHsaAttributedAll> listAttributed);
}