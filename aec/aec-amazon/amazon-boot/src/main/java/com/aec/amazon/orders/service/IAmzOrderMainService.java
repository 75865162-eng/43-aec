package com.aec.amazon.orders.service;


import com.amazon.spapi.model.orders.GetOrdersResponse;
import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.auth.pojo.entity.AmazonAuthority;
import com.aec.amazon.auth.pojo.entity.AmzAuthApiTimelimit;
import com.aec.amazon.auth.service.IRunAmazonService;
import com.aec.amazon.orders.pojo.entity.AmzOrderBuyerShipAddress;
import com.aec.amazon.orders.pojo.entity.AmzOrderMain;

/**
 * <p>
 * 订单main 服务类
 * </p>
 *
 * @author aec team
 * @since 2022-05-14
 */
public interface IAmzOrderMainService extends IService<AmzOrderMain>,IRunAmazonService {

	
	public int saveAddress(AmzOrderBuyerShipAddress entity);
	public void handlerOrderResponse(AmazonAuthority auth,AmzAuthApiTimelimit apilimit,GetOrdersResponse response) ;
	public void removeDataArchive();
 
}
