package com.aec.erp.warehouse.service;


import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.erp.warehouse.pojo.entity.WarehouseType;

public interface IWarehouseTypeService extends IService<WarehouseType> {

	public List<WarehouseType> findByShopid(String shopid);
}
