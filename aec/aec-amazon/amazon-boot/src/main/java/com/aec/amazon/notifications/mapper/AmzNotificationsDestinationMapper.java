package com.aec.amazon.notifications.mapper;

import com.aec.amazon.notifications.pojo.entity.AmzNotificationsDestination;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 * 亚马逊Destination 亚马逊消息接受对象 Mapper 接口
 * </p>
 *
 * @author aec team
 * @since 2022-06-27
 */
@Mapper
public interface AmzNotificationsDestinationMapper extends BaseMapper<AmzNotificationsDestination> {

}
