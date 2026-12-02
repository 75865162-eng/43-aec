package com.aec.amazon.report.service;

import com.aec.amazon.report.pojo.entity.ReportRequestType;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 亚马逊报表类型 服务类
 * </p>
 *
 * @author aec team
 * @since 2022-05-12
 */
public interface IReportRequestTypeService extends IService<ReportRequestType> {

	ReportRequestType findByTypeCode(String requestType);

}
