package com.aec.erp.thirdparty.service;

import com.alibaba.fastjson.JSONObject;
import com.aecob.common.user.UserInfo;
import com.aec.erp.ship.pojo.entity.ShipTransCompany;
import com.aec.erp.ship.pojo.entity.ShipTransCompayServicesZhihui;
import com.aec.erp.thirdparty.pojo.entity.ThirdPartyAPI;

import java.util.List;

public interface IShipTransCompanyZMService {
	public JSONObject getApiJson(UserInfo user , ThirdPartyAPI companyapi, ShipTransCompany stcompany, String ordernum);
}
