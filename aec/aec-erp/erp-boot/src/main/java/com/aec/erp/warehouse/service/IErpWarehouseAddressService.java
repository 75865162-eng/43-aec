package com.aec.erp.warehouse.service;

import com.aec.erp.warehouse.pojo.entity.ErpWarehouseAddress;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author aec team
 * @since 2022-10-29
 */
public interface IErpWarehouseAddressService extends IService<ErpWarehouseAddress> {

	ErpWarehouseAddress getByNumber(String companyid, String addressnum);

}
