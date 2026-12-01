package com.wimoor.amazon.product.controller;

import java.util.Map;

import com.wimoor.amazon.product.service.impl.ProductImageFillService;
import com.wimoor.common.result.Result;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

/**
 * 自动补图调度端点。供 Quartz 定时调用 / 页面立即执行。
 * 走 SchedulerApiUtil 登录本机网关后带 token 访问。
 * 补图耗时较长，采用异步线程执行，端点立即返回，避免网关 504 超时。
 */
@Api(tags = "商品自动补图")
@RestController
@RequestMapping("/api/v1/report/product/productImageFill")
public class ProductImageFillController {
    private static final Logger log = LoggerFactory.getLogger(ProductImageFillController.class);

    @Resource
    private ProductImageFillService productImageFillService;

    @ApiOperation("批量补全缺失主图(image=NULL) - 异步执行")
    @GetMapping("/fill")
    public Result<?> fill(final String marketplaceid, final Integer limit) {
        final int n = limit == null ? 100 : limit;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    log.info("[image-fill] async start, mkt={}, limit={}", marketplaceid, n);
                    Map<String, Object> stat = productImageFillService.fillMissingImages(marketplaceid, n);
                    log.info("[image-fill] async done: {}", stat);
                } catch (Exception e) {
                    log.error("[image-fill] async error", e);
                }
            }
        }, "image-fill-worker").start();
        return Result.success("补图任务已启动");
    }

    /**
     * 同步执行入口，供需要即时统计结果的场景(小批量)调用。
     */
    @ApiOperation("批量补全缺失主图 - 同步执行(小批量)")
    @GetMapping("/fillSync")
    public Result<?> fillSync(String marketplaceid, Integer limit) {
        Map<String, Object> stat = productImageFillService.fillMissingImages(
                marketplaceid, limit == null ? 20 : limit);
        return Result.success(stat);
    }
}
