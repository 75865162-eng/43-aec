package com.aec.amazon.adv.sb.dao;

import java.util.List;
import java.util.Map;

import com.aec.amazon.adv.sb.pojo.*;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvReportAdgroupsHsaMapper extends BaseMapper<AmzAdvReportAdgroupsHsa>{
	void insertBatch(List<AmzAdvReportAdgroupsHsa> list);
	void insertBatchBrand(List<AmzAdvReportAdgroupsHsaBrand> list);
	void insertBatchVideo(List<AmzAdvReportAdgroupsHsaVideo> list);
	void insertBatchAttributed(List<AmzAdvReportAdgroupsHsaAttributedAll> listAttributed);
	List<Map<String,Object>> getAdgroupsHsa(Map<String, Object> param);
}