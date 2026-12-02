package com.aec.amazon.notifications.service;

import com.aec.amazon.auth.service.IRunAmazonService;
import com.aec.amazon.notifications.pojo.entity.AmzNotificationsSubscriptions;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 订阅消息对象 服务类
 * </p>
 *
 * @author aec team
 * @since 2022-06-27
 */
public interface IAmzNotificationsSubscriptionsService extends IService<AmzNotificationsSubscriptions>,IRunAmazonService  {
	public void deleteSubscriptions(String destinationid);
}
