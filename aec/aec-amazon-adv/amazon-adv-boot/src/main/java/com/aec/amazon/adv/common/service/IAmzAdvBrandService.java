package com.aec.amazon.adv.common.service;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;

import com.alibaba.fastjson.JSONObject;
import com.aec.amazon.adv.common.pojo.AmzAdvBrand;
import com.aec.amazon.adv.sb.pojo.AmzAdvSBMedia;
import com.aecob.common.user.UserInfo;

public interface IAmzAdvBrandService extends IService<AmzAdvBrand>{
	
	List<AmzAdvBrand> amzGetBrands(UserInfo user,BigInteger profileId);
	
	List<AmzAdvBrand> getBrandForProfileId(BigInteger profileId, String brandEntityId);

	JSONObject getMediaUrl(BigInteger bigInteger);

	JSONObject completeMedia(UserInfo user,Map<String,String> param);

	JSONObject mediaDescribe(UserInfo user, Map<String, String> param);

	AmzAdvSBMedia loadOldMedia(UserInfo user, Map<String, String> param);
}
