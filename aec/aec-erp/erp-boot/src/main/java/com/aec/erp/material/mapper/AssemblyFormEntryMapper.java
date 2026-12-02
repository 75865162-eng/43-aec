package com.aec.erp.material.mapper;

import java.util.List;
import java.util.Map;

import com.aec.erp.ship.pojo.dto.ShipInboundItemVo;
import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.erp.material.pojo.entity.AssemblyFormEntry;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AssemblyFormEntryMapper extends BaseMapper<AssemblyFormEntry> {
	List<Map<String, Object>> selectByFormid(@Param("formid")String formid,@Param("shopid")String shopid);

	List<AssemblyFormEntry> selectEntityByFormid(String formid);

	List<Map<String, Object>> selectAssemblyFormByPurchaseEntryId(String entryid);
	Integer selectNeedProcess(@Param("materialid")String materialid,@Param("warehouseid") String warehouseid,@Param("shopid") String shopid);
	List<ShipInboundItemVo> findItemListByFormids(@Param("list")List<String> list);
}
