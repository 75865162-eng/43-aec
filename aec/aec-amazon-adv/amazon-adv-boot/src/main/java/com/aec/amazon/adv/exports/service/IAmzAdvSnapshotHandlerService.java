package com.aec.amazon.adv.exports.service;



import com.alibaba.fastjson.JSONReader;
import com.aec.amazon.adv.common.pojo.AmzAdvAuth;
import com.aec.amazon.adv.common.pojo.AmzAdvProfile;
import com.aec.amazon.adv.report.pojo.AmzAdvSnapshot;

public interface IAmzAdvSnapshotHandlerService  {
 
	/**
	 * 获取快照
	 */
	public void requestSnapshot(String recordType,String campaignType);
	
	//public int readSnapshot(String recordType,String campaignType);
	public void readSnapshot();
	public void requestStoreBrand() ;
	public void requestApiSnapshot();
	public void requestStoreBrand(AmzAdvProfile amzAdvProfile);
	public void readSnapshot(String id);
	public void requestApiCampBudgetRuleSnapshot();
	public boolean readSnapshotJSON(AmzAdvProfile profile, AmzAdvSnapshot record, JSONReader reader);

    public void readSnapshotScheduled();
}
