package com.aec.erp.purchase.alibaba.service;

import com.aec.erp.purchase.alibaba.pojo.entity.PurchaseAlibabaSettlement;
import com.aec.erp.purchase.alibaba.pojo.entity.PurchaseAlibabaSettlementOrderReturn;

import org.apache.poi.ss.usermodel.Workbook;

import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author aec team
 * @since 2023-11-01
 */
public interface IPurchaseAlibabaSettlementOrderReturnService extends IService<PurchaseAlibabaSettlementOrderReturn> {
	public Boolean paySettlementSheetOrder(Workbook workbook, PurchaseAlibabaSettlement settlement);
}
