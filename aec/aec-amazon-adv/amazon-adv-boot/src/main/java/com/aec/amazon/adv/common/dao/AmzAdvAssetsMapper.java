package com.aec.amazon.adv.common.dao;

import java.util.List;

import com.aec.amazon.adv.common.pojo.AmzAdvAssets;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvAssetsMapper extends BaseMapper<AmzAdvAssets>{
	void insertBatch(List<AmzAdvAssets> list);
}