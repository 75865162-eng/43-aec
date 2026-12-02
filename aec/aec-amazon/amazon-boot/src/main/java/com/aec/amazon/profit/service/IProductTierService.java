package com.aec.amazon.profit.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.profit.pojo.entity.ProductTier;

public interface IProductTierService extends IService<ProductTier> {

	ProductTier selectByPKey(String productTierId);

}
