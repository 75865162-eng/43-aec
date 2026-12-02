package com.aec.amazon.report.service;

import com.aec.amazon.report.pojo.vo.PerformanceVo;

public interface IReportAmzPerformanceService {
	   public PerformanceVo getPerformance(String shopid,String groupid);
}
