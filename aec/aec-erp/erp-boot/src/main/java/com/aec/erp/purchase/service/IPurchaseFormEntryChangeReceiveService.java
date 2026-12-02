package com.aec.erp.purchase.service;

import com.aecob.common.user.UserInfo;

import java.util.Map;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.erp.purchase.pojo.entity.PurchaseFormEntryChangeReceive;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author aec team
 * @since 2024-03-12
 */
public interface IPurchaseFormEntryChangeReceiveService extends IService<PurchaseFormEntryChangeReceive> {

	Map<String, Object> saveMineAndinStock(PurchaseFormEntryChangeReceive assembRecord, UserInfo user);

	void cancelInstock(PurchaseFormEntryChangeReceive receive, UserInfo user);

}
