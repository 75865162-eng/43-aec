package com.aec.amazon.orders.service;

import com.amazon.spapi.model.messaging.GetMessagingActionsForOrderResponse;
import com.aec.amazon.auth.pojo.entity.AmazonAuthority;

public interface IAmzOrderMessagingService {
    public GetMessagingActionsForOrderResponse getMessagingActionsForOrder(AmazonAuthority auth , String amazonOrderId, String marketplaceid);
}
