package com.wimoor.amazon.product.controller;

import java.util.Map;

import com.wimoor.amazon.product.service.impl.ProductImageFillService;
import com.wimoor.common.result.Result;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

/**
 * 自动补图调度端点。供 Quartz 定时调用 / 页面立即执行。
 * 走 SchedulerApiUtil 登录本机网关后带 token 访问。
 */
@Api(tags = "商品自动补图")
@RestController
@RequestMapping("/api/v1/report/product/productImageFill")
public class ProductImageFillController {

    @Resource
    private ProductImageFillService productImageFillService;

    @ApiOperation("批量补全缺失主图(image=NULL)")
    @GetMapping("/fill")
    public Result<?> fill(String marketplaceid, Integer limit) {
        Map<String, Object> stat = productImageFillService.fillMissingImages(
                marketplaceid, limit == null ? 200 : limit);
        return Result.success(stat);
    }
}
