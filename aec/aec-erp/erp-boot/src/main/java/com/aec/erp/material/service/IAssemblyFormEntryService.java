package com.aec.erp.material.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.erp.material.pojo.entity.AssemblyFormEntry;

public interface IAssemblyFormEntryService extends IService<AssemblyFormEntry> {
	List<Map<String, Object>> selectByFormid(String formid,String shopid);

	List<AssemblyFormEntry> selectEntityByFormid(String formid);
	public Integer selectNeedProcess(String materialId,String warehouseid,String shopid);
	List<Map<String, Object>> selectAssemblyFormByPurchaseEntryId(String entryid,String shopid);
	
	
}
