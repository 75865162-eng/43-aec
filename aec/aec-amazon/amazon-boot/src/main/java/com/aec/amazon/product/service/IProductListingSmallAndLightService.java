package com.aec.amazon.product.service;

import java.util.List;

import com.aec.amazon.auth.pojo.entity.AmazonAuthority;

public interface IProductListingSmallAndLightService {

	void refreshSmallAndLight(AmazonAuthority auth, String sku, List<String> marketplaces);

}
