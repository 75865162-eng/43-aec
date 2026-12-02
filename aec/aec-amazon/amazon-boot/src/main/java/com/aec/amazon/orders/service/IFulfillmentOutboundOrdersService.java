package com.aec.amazon.orders.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.auth.service.IRunAmazonService;
import com.aec.amazon.orders.pojo.dto.OrdersFulfillmentDTO;
import com.aec.amazon.orders.pojo.entity.FulfillmentOutboundOrder;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface IFulfillmentOutboundOrdersService extends IService<FulfillmentOutboundOrder>, IRunAmazonService {
    String getFulfillmentOrders(String authid);

    IPage<FulfillmentOutboundOrder> getList(OrdersFulfillmentDTO dto);
}
