package com.aec.amazon.performance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.performance.pojo.dto.PerformanceReportListDTO;
import com.aec.amazon.performance.pojo.entity.AmzCouponPerformanceReport;
import com.aec.amazon.performance.pojo.entity.AmzPromotionsPerformanceReport;

import java.util.Map;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author aec team
 * @since 2022-06-17
 */
public interface IAmzPromotionsPerformanceReportService extends IService<AmzPromotionsPerformanceReport> {

    IPage<Map<String,Object>> findByCondition(PerformanceReportListDTO dto);
}
