package com.aec.amazon.inbound.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.inbound.pojo.entity.ShipAddressTo;
import com.aec.amazon.inbound.pojo.entity.ShipInboundShipment;

public interface IShipAddressToService extends IService<ShipAddressTo> {

	ShipAddressTo getToAddress(ShipInboundShipment ship);
	
}
