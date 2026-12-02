package com.aec.amazon.inboundV2.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.amazon.inbound.pojo.vo.ShipInboundShipmenSummarytVo;
import com.aec.amazon.inbound.pojo.vo.SummaryShipmentVo;
import com.aec.amazon.inboundV2.pojo.entity.ShipInboundShipmentItem;

@Mapper
public interface ShipInboundShipmentItemV2Mapper extends BaseMapper<ShipInboundShipmentItem> {

	ShipInboundShipmenSummarytVo summaryShipmentItem(String shipmentid);

	List<Map<String, Object>> selectByShipmentid(String shipmentid);
	  
	SummaryShipmentVo selectitemList( @Param("shipmentid") String shipmentid);
	  
	void updateByInventoryDetail(@Param("authid")String authid);
}
