package com.aec.amazon.auth.service.impl;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.aec.amazon.auth.mapper.FollowOfferMapper;
import com.aec.amazon.auth.pojo.entity.FollowOffer;
import com.aec.amazon.auth.service.IFollowOfferService;


@Service("followOfferService")
public class FollowOfferServiceImpl extends ServiceImpl<FollowOfferMapper, FollowOffer> implements IFollowOfferService{
	
	public List<Map<String,Object>> getNeedUpdate() {
		return this.baseMapper.getNeedUpdate();
	}

	public int updateSellerName(String sellerid, String sellerName, int refreshnum) {
		return this.baseMapper.updateSellerName(sellerid, sellerName, refreshnum);
		
	}

}
