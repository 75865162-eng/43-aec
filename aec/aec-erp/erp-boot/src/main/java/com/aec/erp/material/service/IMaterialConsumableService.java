package com.aec.erp.material.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aecob.common.user.UserInfo;
import com.aec.erp.material.pojo.dto.MaterialConsumableDTO;
import com.aec.erp.material.pojo.entity.MaterialConsumable;
import com.aec.erp.material.pojo.vo.MaterialConsumableVO;
import com.aec.erp.ship.pojo.dto.ConsumableOutFormDTO;

public interface IMaterialConsumableService extends IService<MaterialConsumable> {
	List<MaterialConsumable> selectByMainmid(String materialid);
	public List<MaterialConsumableVO> selectConsumableByMainmid(String id,String warehouseid ,String shopid) ;
	public 	List<Map<String, Object>> selectConsumableByMainSKU(String shopid,String warehouseid,List<Map<String,Object>> skulist);
	public List<Map<String, Object>> findConsumableDetailList(Map<String,Object> maps);
	int deleteByMainmid(String materialid);
	List<MaterialConsumableVO> selectConsumableByMainmid(String materialid,String shopid);
	List<MaterialConsumableVO> selectConsumableBySubmid(String materialid,String warehouseid,String shopid);

	int saveInventoryConsumable(UserInfo user, ConsumableOutFormDTO dto);

	List<Map<String, Object>> findConsumableHistory(String shopid, String shipmentid);

	List<Map<String, Object>> findConsumableDetailByShipment(String shopid, String shipmentid);
	List<Map<String, Object>> findConsumableDetailBySkuList(UserInfo user, MaterialConsumableDTO dto);
	void updateCons(UserInfo user, Map<String, Object> dto);
	void clearCons(UserInfo user, List<String> dto);
}
