package com.aec.erp.purchase.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.erp.purchase.pojo.entity.PurchasePlanConsumableItem;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author aec team
 * @since 2023-05-08
 */
public interface IPurchasePlanConsumableItemService extends IService<PurchasePlanConsumableItem> {

	Map<String,Object> getSummary(String shopid, String planid);
	public List<Map<String, Object>> getList(String shopid, String warehouseid);

}
