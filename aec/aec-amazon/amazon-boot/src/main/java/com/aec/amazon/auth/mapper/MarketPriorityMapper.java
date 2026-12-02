package com.aec.amazon.auth.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.amazon.auth.pojo.entity.MarketPriority;
import com.aec.amazon.auth.pojo.entity.Marketplace;
@Mapper
public interface MarketPriorityMapper extends BaseMapper<MarketPriority>{

	List<Marketplace> findMarketplaceByGroup(String groupid);
	
}
