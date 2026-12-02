package com.aec.amazon.adv.exports.service;

import com.aec.amazon.adv.common.pojo.AmzAdvProfile;

public interface IAmzAdvSnapshotHandlerApiService {
	public void requestHsaCampaign(AmzAdvProfile profile) ;
	public void requestHsaKeyword(AmzAdvProfile profile);
	public void requestHsaAdgroups(AmzAdvProfile profile);
	public void requestSPCampProductTargeNegative(AmzAdvProfile profile);
	public void requestSDProductTargeNegative(AmzAdvProfile profile);
	public void requestHsaTarget(AmzAdvProfile profile);
	public void requestHsaAds(AmzAdvProfile profile);
	public void requestSPBudgetRule(AmzAdvProfile profile);
	public void requestSBBudgetRule(AmzAdvProfile profile);
	public void requestSDBudgetRule(AmzAdvProfile profile);
	public void requestCampBudgetRule(AmzAdvProfile profile);
}
