package com.aec.amazon.adv.sb.dao;

import com.aec.amazon.adv.sb.pojo.AmzAdvSBMedia;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvSBMediaMapper extends BaseMapper<AmzAdvSBMedia>{

	AmzAdvSBMedia loadOldMedia(String profileId);
 
}