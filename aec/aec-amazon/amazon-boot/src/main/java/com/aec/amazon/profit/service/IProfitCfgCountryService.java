package com.aec.amazon.profit.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.profit.pojo.entity.ProfitConfigCountry;


public interface IProfitCfgCountryService extends IService<ProfitConfigCountry> {

	int update(ProfitConfigCountry temp);

	int insert(ProfitConfigCountry temp);

	List<ProfitConfigCountry> findByProfitId(String profitCfgId);

}
