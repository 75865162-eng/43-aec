package com.aec.amazon.common.service;

import java.util.Map;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.common.pojo.entity.EstimatedSales;
import com.aecob.common.user.UserInfo;

public interface IEstimatedSalesService extends IService<EstimatedSales>{
 
	EstimatedSales findEstimatedSales(Map<String, Object> param);
	
	Boolean updateEstimatedSale(UserInfo user, Map<String, Object> param);
	
	Boolean checkEstimatedSaleIsinvalid(EstimatedSales estimatedSales);
	
	void checkEstimatedSaleIsinvalid();

	int deleteEstimatedSale(UserInfo user, Map<String, Object> param);
}
