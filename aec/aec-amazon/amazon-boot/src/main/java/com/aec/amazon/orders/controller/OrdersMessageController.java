package com.aec.amazon.orders.controller;

import com.aec.amazon.auth.pojo.entity.AmazonAuthority;
import com.aec.amazon.auth.service.IAmazonAuthorityService;
import com.aec.amazon.auth.service.IAmazonGroupService;
import com.aec.amazon.auth.service.IMarketplaceService;
import com.aec.amazon.orders.service.*;
import com.aec.amazon.summary.service.ISummaryOrderReportService;
import com.aecob.common.result.Result;
import com.aecob.common.service.IPictureService;
import com.aecob.common.service.ISerialNumService;
import com.aecob.common.service.impl.StorageService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.Date;

/**
 * <p>
 * 订单抓取 前端控制器
 * </p>
 *
 * @author aec team
 * @since 2022-05-14
 */
@Api(tags = "订单消息接口")
@RestController
@Component("ordersMessageController")
@Slf4j
@RequestMapping("/api/v0/orders/message")
public class OrdersMessageController {
	@Resource
	IAmzOrderMessagingService amzOrderMessagingService;
	@Resource
	IAmazonAuthorityService amazonAuthorityService;
	@ApiOperation(value = "获取订单消息Actions")
	@GetMapping("/getMessagingActionsForOrder")
	public Result<?> refreshOrderAction(String amazonauthid,String amazonOrderId,String marketplaceId) {
		AmazonAuthority auth = amazonAuthorityService.getById(amazonauthid);
		return Result.success(amzOrderMessagingService.getMessagingActionsForOrder(auth,amazonOrderId, marketplaceId));
	}


}

