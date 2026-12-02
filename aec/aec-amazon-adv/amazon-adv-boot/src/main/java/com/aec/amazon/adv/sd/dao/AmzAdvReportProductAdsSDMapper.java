package com.aec.amazon.adv.sd.dao;

import java.util.List;
import java.util.Map;

import com.aec.amazon.adv.sd.pojo.*;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvReportProductAdsSDMapper extends BaseMapper<AmzAdvReportProductAdsSD>{
     
	void insertBatch(List<AmzAdvReportProductAdsSD> list);

	void insertBatchAttributed(List<AmzAdvReportProductadsSDAttributedAll> listAttributed);

	void insertBatchPurchase(List<AmzAdvReportSDPurchaseProduct> listPurchase);

    List<Map<String, Object>> getProductAds(Map<String, Object> param);
}