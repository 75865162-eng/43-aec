package com.aec.erp.material.controller;


import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.aecob.common.result.Result;
import com.aecob.common.service.impl.SystemControllerLog;
import com.aecob.common.user.UserInfo;
import com.aecob.common.user.UserInfoContext;
import com.aec.erp.material.pojo.entity.StockCycle;
import com.aec.erp.material.service.IStockCycleService;

import io.swagger.annotations.Api;
import lombok.RequiredArgsConstructor;

import java.util.List;

@Api(tags = "产品安全库存")
@SystemControllerLog(  "产品安全库存")
@RestController
@RequestMapping("/api/v1/material/stockcycle")
@RequiredArgsConstructor
public class MaterialStockCycleController {
	final IStockCycleService iStockCycleService;

	@SystemControllerLog("更新仓库备货周期和最小补货周期")
	@PostMapping("/updateStockByChange")
	@Transactional
	public Result<Boolean> updateStockAction(@RequestBody List<StockCycle> list){
		UserInfo userinfo = UserInfoContext.get();
		Boolean result=true;
		for(StockCycle sc:list){
			  result=iStockCycleService.updateStockCycle(sc, userinfo);
		}
		return Result.success(result);
	}
}
