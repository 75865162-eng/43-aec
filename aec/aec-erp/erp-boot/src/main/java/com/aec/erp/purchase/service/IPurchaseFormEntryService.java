package com.aec.erp.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.common.user.UserInfo;
import com.aec.erp.purchase.pojo.dto.PurchaseTimeDTO;
import com.aec.erp.purchase.pojo.entity.PurchaseFormEntry;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;

public interface IPurchaseFormEntryService extends IService<PurchaseFormEntry>{

	Map<String, Object> summaryBySupplier(String shopid,String supplier);

	void downloadPurchaseInfoWord(HttpServletResponse response, Map<String, Object> map, UserInfo userinfo);

	PurchaseFormEntry getByNumberSku(String companyid, String number, String sku);
	IPage<Map<String, Object>> getPurchaseTimeList(PurchaseTimeDTO dto);

	void downloadTimeList(SXSSFWorkbook workbook, PurchaseTimeDTO dto);

    Object downloadPurchaseInfoData(Map<String, Object> map, UserInfo userinfo);

	List<Map<String, Object>> summaryProductBySupplier(String shopid, String supplier);
}
