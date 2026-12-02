package com.aec.amazon.performance.contorller;

import com.aec.amazon.performance.pojo.dto.PerformanceReportListDTO;
import com.aec.amazon.performance.service.IAmzCouponPerformanceReportService;
import com.aec.amazon.performance.service.IAmzPromotionsPerformanceReportService;
import com.aecob.common.result.Result;
import com.aecob.common.user.UserInfo;
import com.aecob.common.user.UserInfoContext;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Api(tags = "Coupon接口")
@RestController
@RequestMapping("/api/v0/rpt/performance/promotions")
@RequiredArgsConstructor
public class AmzPromotionsPerformanceReportController {
    final IAmzPromotionsPerformanceReportService iAmzPromotionsPerformanceReportService;
    @ApiOperation(value = "刷新接受信息的Destination")
    @PostMapping("/list")
    public Result<?> listAction(@RequestBody PerformanceReportListDTO dto ){
        UserInfo userInfo = UserInfoContext.get();
        dto.setShopid(userInfo.getCompanyid());
        return Result.success(iAmzPromotionsPerformanceReportService.findByCondition(dto));
    }
}