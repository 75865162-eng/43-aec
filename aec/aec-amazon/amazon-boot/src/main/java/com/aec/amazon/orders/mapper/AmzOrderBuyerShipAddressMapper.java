package com.aec.amazon.orders.mapper;


import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.amazon.orders.pojo.entity.AmzOrderBuyerShipAddress;

/**
 * <p>
 * 订单备注 Mapper 接口
 * </p>
 *
 * @author aec team
 * @since 2022-05-14
 */
@Mapper
public interface AmzOrderBuyerShipAddressMapper extends BaseMapper<AmzOrderBuyerShipAddress> {

}
