package com.aec.amazon.adv.common.service;

import com.alibaba.fastjson.JSONReader;
import com.aec.amazon.adv.common.pojo.AmzAdvProfile;
import com.aec.amazon.adv.report.pojo.AmzAdvRequest;

public interface IAmzAdvHttpClientResponseHandler {
	public Boolean treatReport(AmzAdvProfile profile, AmzAdvRequest request,JSONReader	 jsonReader) ;
}
