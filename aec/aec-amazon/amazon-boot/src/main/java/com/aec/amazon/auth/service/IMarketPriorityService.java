package com.aec.amazon.auth.service;


import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.auth.pojo.entity.MarketPriority;
import com.aec.amazon.auth.pojo.entity.Marketplace;
import com.aecob.common.user.UserInfo;

public interface IMarketPriorityService extends IService<MarketPriority> {

	public String saveMarketPriority(UserInfo userinfo, List<MarketPriority> list) ;

	public List<Marketplace> findMarketplaceByGroup(String groupid);
}
