package com.aec.amazon.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.stereotype.Component;

import com.aec.amazon.notifications.service.impl.AwsSQSService;
import com.aec.amazon.orders.service.IAmzOrderItemService;
import com.aec.amazon.product.service.IProductCatalogItemService;
import com.aec.amazon.product.service.IProductListingsItemService;
import com.aec.amazon.product.service.IProductProductPriceService;

@Component
public class ApplicationClosedEventListener implements ApplicationListener<ContextClosedEvent> {
    private static Logger logger = LoggerFactory.getLogger(ApplicationClosedEventListener.class);
    @Autowired
    AwsSQSService awsSQSService;
    @Autowired
    IAmzOrderItemService iAmzOrderItemService;
    @Autowired
    IProductListingsItemService  iProductCaptureListingsItemService;
    @Autowired
    IProductCatalogItemService iProductCaptureCatalogItemService;
    @Autowired
    IProductProductPriceService iProductCaptureProductPriceService;
    @Override
    public void onApplicationEvent(ContextClosedEvent contextClosedEvent) {
    	awsSQSService.stopTask();
    	//iAmzOrderItemService.stopTask();
    	//iProductCaptureListingsItemService.stopTask();
    	//iProductCaptureCatalogItemService.stopTask();
    	//iProductCaptureProductPriceService.stopTask();
        logger.info("程序已停止");
    }
}
