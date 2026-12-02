package com.aec.amazon.adv.report.service;

import com.aec.amazon.adv.common.service.IService;
import com.aec.amazon.adv.sp.pojo.AmzAdvReportPlacement;
 

public interface IAmzAdvReportPlacementService   extends IService<AmzAdvReportPlacement>{
	AmzAdvReportPlacement loadIDByPlacementName(String name);
}
