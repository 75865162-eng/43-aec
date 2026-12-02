package com.aec.amazon.notifications.service.impl;

import com.aec.amazon.notifications.pojo.entity.AmzNotifications;
import com.aec.amazon.notifications.mapper.AmzNotificationsMapper;
import com.aec.amazon.notifications.service.IAmzNotificationsService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author aec team
 * @since 2022-06-21
 */
@Service
public class AmzNotificationsServiceImpl extends ServiceImpl<AmzNotificationsMapper, AmzNotifications> implements IAmzNotificationsService {

}
