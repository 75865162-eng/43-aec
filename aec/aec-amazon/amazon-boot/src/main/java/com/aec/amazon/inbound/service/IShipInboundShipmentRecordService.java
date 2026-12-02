package com.aec.amazon.inbound.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.inbound.pojo.entity.ShipInboundShipment;
import com.aec.amazon.inbound.pojo.entity.ShipInboundShipmentRecord;

public interface IShipInboundShipmentRecordService  extends IService<ShipInboundShipmentRecord> {
	void saveRecord(ShipInboundShipment shipInboundShipment);
}
