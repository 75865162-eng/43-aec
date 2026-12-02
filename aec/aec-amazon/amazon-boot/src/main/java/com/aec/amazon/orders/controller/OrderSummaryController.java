package com.aec.amazon.orders.controller;

import com.aec.amazon.common.service.ISummaryDataService;
import com.aec.amazon.orders.pojo.dto.AmazonOrderSummaryDTO;
import com.aec.amazon.orders.service.ISummaryAllService;
import com.aec.amazon.summary.service.IOrdersSumService;
import com.aecob.common.result.Result;
import com.aecob.common.service.impl.SystemControllerLog;
import com.aecob.common.user.UserInfo;
import com.aecob.common.user.UserInfoContext;
import io.swagger.annotations.Api;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
 
 


@Api(tags = "今日订单接口")
@RestController
@RequestMapping("/api/v0/orders/osum")
@SystemControllerLog( "订单汇总")
public class OrderSummaryController {


	@Resource
	ISummaryDataService summaryDataService;
	@Resource
	IOrdersSumService ordersSumService;
	@Resource
	ISummaryAllService summaryAllService;
	
	@PostMapping("/search")
	public Result<Map<String, Object>> getSearchAction(@RequestBody AmazonOrderSummaryDTO model)  {
		UserInfo userinfo = UserInfoContext.get();
		Map<String, Object> resultMap = ordersSumService.searchOrderSummary(userinfo,model);
		return Result.success(resultMap) ;
	}

	@GetMapping(value = "/getOrderChannel")
	public Result<List<Map<String, Object>>> getOrderChannelAction() {
		UserInfo userinfo = UserInfoContext.get();
		return Result.success(ordersSumService.getOrderChannel(userinfo.getCompanyid()));
	}
	
	@PostMapping("/orderDaysSummaryAll")
	public Result<Map<String, Object>> orderDaysSummaryAll(@RequestBody Map<String,Object> model)  {
		Map<String, Object> resultMap = summaryAllService.orderDaysSummaryAll(model);
		return Result.success(resultMap) ;
	}

	@PostMapping("/orderMonthsSummaryAll")
	public Result<Map<String, Object>> orderMonthsSummaryAll(@RequestBody Map<String,Object> model)  {
		UserInfo userinfo = UserInfoContext.get();
		model.put("shopid", userinfo.getCompanyid());
		Map<String, Object> resultMap = summaryAllService.orderMonthsSummaryAll(model);
		return Result.success(resultMap) ;
	}

	@PostMapping("/orderSummaryAll")
	public Result<BigDecimal> orderSummaryAll(@RequestBody Map<String,Object> model)  {
		 UserInfo userinfo = UserInfoContext.get();
		 if(model==null){
			 model=new HashMap<String,Object>();
		 }
		 if(userinfo==null){
			 return Result.failed("用户信息为空");
		 }
		 model.put("shopid", userinfo.getCompanyid());
		 BigDecimal resultMap = summaryAllService.orderSummaryAll(model);
		return Result.success(resultMap) ;
	}

}
