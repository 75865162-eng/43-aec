package com.aec.amazon.product.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.product.pojo.entity.ProductInfoStatusDefine;
import com.aecob.common.user.UserInfo;

public interface IProductInfoStatusService extends IService<ProductInfoStatusDefine>{

	List<ProductInfoStatusDefine> getProStatusByShop(String shopid);

	int updateProductInfoStatus(boolean isupdate, UserInfo user, String id, String name, String remark, String color);
	
	int deleteProductInfoStatus(String id,String shopid);
}
