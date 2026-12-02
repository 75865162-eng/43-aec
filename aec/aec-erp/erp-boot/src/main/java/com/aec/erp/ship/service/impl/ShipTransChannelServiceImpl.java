package com.aec.erp.ship.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.aec.erp.ship.mapper.ShipTransChannelMapper;
import com.aec.erp.ship.pojo.entity.ShipTransChannel;
import com.aec.erp.ship.service.IShipTransChannelService;

@Service("shipTransChannelService")
public class ShipTransChannelServiceImpl extends  ServiceImpl<ShipTransChannelMapper,ShipTransChannel> implements IShipTransChannelService {
     
	@Override
	public List<ShipTransChannel> selectByshopid(String shopid,String name) {
		// TODO Auto-generated method stub
		return this.baseMapper.selectListByshopid(shopid,name);
	}

}
