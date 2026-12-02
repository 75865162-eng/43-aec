package com.aec.amazon.performance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.performance.pojo.dto.PerformanceReportListDTO;
import com.aec.amazon.performance.pojo.entity.AmzCouponPerformanceReport;
import java.util.Map;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author aec team
 * @since 2022-06-17
 */
public interface IAmzCouponPerformanceReportService  extends IService<AmzCouponPerformanceReport> {

    IPage<Map<String,Object>> findByCondition(PerformanceReportListDTO dto);
}
