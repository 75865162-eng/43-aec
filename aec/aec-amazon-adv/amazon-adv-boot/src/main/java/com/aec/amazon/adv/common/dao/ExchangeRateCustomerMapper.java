package com.aec.amazon.adv.common.dao;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;

import com.aec.amazon.adv.common.pojo.ExchangeRateCustomer;

import com.aec.amazon.base.BaseMapper;

@Mapper
public interface ExchangeRateCustomerMapper extends BaseMapper<ExchangeRateCustomer> {
	List<Map<String,Object>> getMyExchangeRate(String shopid);
}