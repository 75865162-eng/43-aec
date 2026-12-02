package com.aec.amazon.profit.service;

import java.math.BigDecimal;

import com.aec.amazon.auth.pojo.entity.AmazonAuthority;
import com.aec.amazon.common.pojo.entity.DimensionsInfo;
import com.aec.amazon.product.pojo.entity.ProductInfo;
import com.aec.amazon.profit.pojo.vo.CostDetail;

public interface ICalculateProfitService {
	public CostDetail getProfit(ProductInfo info, BigDecimal price, AmazonAuthority auth,DimensionsInfo dim_local,BigDecimal cost,String profitcfgid) ;
}
