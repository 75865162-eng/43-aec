package com.aec.finance.closing.service.impl;

import com.aec.common.user.UserInfoContext;
import com.aec.finance.closing.service.IFinClosingTemplateHandlerService;
import com.aec.finance.closing.service.strategy.FinClosingTemplateStrategyFactory;
import com.aec.finance.closing.service.strategy.IFinClosingTemplateStrategy;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

@Service
public class FinClosingTemplateHandlerServiceImpl implements IFinClosingTemplateHandlerService {

    @Resource
    private FinClosingTemplateStrategyFactory strategyFactory;

    @Override
    public void handleAmazonPaymentTemplate(String templateid,String period) {
        IFinClosingTemplateStrategy strategy = strategyFactory.getStrategy("amzpayment");
        strategy.generateVoucher(UserInfoContext.get(),templateid,period);
    }

    @Override
    public void generateVoucher(String templateid) {
        IFinClosingTemplateStrategy strategy = strategyFactory.getStrategy("amzpayment");
        strategy.generateVoucher(UserInfoContext.get(),templateid,null);
    }
}
