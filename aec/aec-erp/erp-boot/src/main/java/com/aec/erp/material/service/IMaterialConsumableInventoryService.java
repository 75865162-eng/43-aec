package com.aec.erp.material.service;

import com.aecob.common.user.UserInfo;
import com.aec.erp.material.pojo.entity.MaterialConsumableInventory;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author aec team
 * @since 2023-05-09
 */
public interface IMaterialConsumableInventoryService extends IService<MaterialConsumableInventory> {
	Boolean save(UserInfo user, String id, String warehouseid, BigDecimal residue);
}
