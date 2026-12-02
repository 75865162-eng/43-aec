package com.aec.erp.stock.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aecob.common.user.UserInfo;
import com.aec.erp.stock.pojo.entity.StockTaking;
import com.aec.erp.stock.pojo.entity.StockTakingItemShelf;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author aec team
 * @since 2023-07-03
 */
public interface IStockTakingItemShelfService extends IService<StockTakingItemShelf> {

	void stockTakingInvOperate(StockTaking stocktaking, UserInfo user);

}
