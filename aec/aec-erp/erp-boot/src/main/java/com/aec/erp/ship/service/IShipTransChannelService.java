package com.aec.erp.ship.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.erp.ship.pojo.entity.ShipTransChannel;

public interface IShipTransChannelService extends IService<ShipTransChannel>{

	List<ShipTransChannel> selectByshopid(String shopid,String name);

}
