package com.aec.amazon.product.service;

import com.aec.amazon.product.pojo.entity.MerchantShippingGroup;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author aec team
 * @since 2023-07-12
 */
public interface IMerchantShippingGroupService extends IService<MerchantShippingGroup> {

	List<MerchantShippingGroup> listGroups(String amazonauthid, String marketplaceid);
	
	public List<MerchantShippingGroup> refreshListGroups(String amazonauthid, String marketplaceid);
}
