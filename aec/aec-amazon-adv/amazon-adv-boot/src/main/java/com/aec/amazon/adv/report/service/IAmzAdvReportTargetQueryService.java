package com.aec.amazon.adv.report.service;

import java.util.Map;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.aec.amazon.adv.common.service.IService;
import com.aec.amazon.adv.sp.pojo.AmzAdvReportTargetQuery;
 

public interface IAmzAdvReportTargetQueryService extends IService<AmzAdvReportTargetQuery> {
	
	public PageList<Map<String, Object>> getProductTargeQueryList(Map<String,Object> map, PageBounds pageBounds);
	
	public Map<String,Object> getProductTargeQueryChart(Map<String,Object> map);
	
}
