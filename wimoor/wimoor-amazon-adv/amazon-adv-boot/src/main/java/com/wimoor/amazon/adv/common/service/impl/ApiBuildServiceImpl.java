package com.wimoor.amazon.adv.common.service.impl;

import java.util.*;

import com.wimoor.amazon.adv.common.dao.AmzAdvProfileMapper;
import com.wimoor.amazon.adv.exports.service.IAmzAdvSnapshotHandlerService;
import com.wimoor.amazon.adv.report.pojo.AmzAdvSnapshot;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import com.wimoor.amazon.adv.common.pojo.AmzAdvAuth;
import com.wimoor.amazon.adv.common.pojo.AmzAdvProfile;
import com.wimoor.amazon.adv.common.pojo.AmzRegion;
import com.wimoor.amazon.adv.common.pojo.BaseException;
import com.wimoor.amazon.adv.common.service.ApiBuildService;
import com.wimoor.amazon.adv.common.service.IAmzAdvAuthService;
import com.wimoor.amazon.adv.common.service.IAmzAdvHttpClientResponseHandler;
import com.wimoor.amazon.adv.report.pojo.AmzAdvRequest;
import com.wimoor.amazon.adv.utils.HttpClientUtil;
import com.wimoor.common.GeneralUtil;
import com.wimoor.common.mvc.BizException;

import tk.mybatis.mapper.entity.Example;
import tk.mybatis.mapper.util.StringUtil;

@Service("apiBuildService")
public class ApiBuildServiceImpl implements ApiBuildService {
    Date serverBusyTime=null;
    @Lazy
    @Autowired
    IAmzAdvAuthService amzAdvAuthService;
    @Autowired
    private AmzAdvProfileMapper amzAdvProfileMapper;

	public void setBusyTime(Date date) {
		// TODO Auto-generated method stub
		serverBusyTime=date;
	}
	
    public boolean isBusy() {
		if(serverBusyTime==null) {
			Calendar c=Calendar.getInstance();
			c.add(Calendar.DATE, -1);
			serverBusyTime=c.getTime();
		}
    	return GeneralUtil.distanceOfSecond(serverBusyTime, new Date())<10;
    }
	private void handlerBaseException(BaseException e) {
		e.printStackTrace();//HTTP 401 Unauthorized
		if(e!=null && e.getMessage()!=null) {
			if (e.getMessage().contains("Server is busy. Try again later")
					||"Too Many Requests".equals(e.getMessage())
					|| e.getMessage().contains("timed out")
					||e.getMessage().contains("Remote host closed connection during handshake")
					|| (e.getCode()!=null&&e.getCode().contains("Too Many Requests"))) {
				BaseException be = new BaseException("亚马逊系统繁忙！");
				serverBusyTime=new Date();
				be.setCode(BaseException.AmazonBusy);
				throw be;
			}else {
				throw e;
			}
		}
	}

	/** HTTP 调用单元，供统一重试执行器回调 */
	@FunctionalInterface
	private interface HttpCall {
		String invoke() throws Exception;
	}

	/**
	 * 生产级统一重试执行器：
	 * - 429 / 5xx / 网络抖动：指数退避重试（2s→4s→8s），优先遵循 Retry-After；
	 * - 401 鉴权失效：强制刷新一次 token 后重放（仅一次，避免死循环）；
	 * - 其他 4xx：立即抛出，由调用方处理。
	 * 仅用于幂等的 GET/DELETE 查询；写接口（POST/PUT）由调用方按业务幂等键自行决定是否接入。
	 */
	private String executeWithRetry(HttpCall call, AmzAdvAuth auth, int maxAttempts) throws BizException {
		BizException last = null;
		for (int attempt = 0; attempt < maxAttempts; attempt++) {
			try {
				return call.invoke();
			} catch (BizException e) {
				last = e;
				// 401：刷新 token 后重放一次
				if (e instanceof BaseException && ((BaseException) e).isUnauthorized() && attempt == 0) {
					try {
						if (auth != null) {
							amzAdvAuthService.refreshToken(auth);
						}
						continue;
					} catch (Exception refreshEx) {
						refreshEx.printStackTrace();
						throw e;
					}
				}
				// 429/5xx/繁忙：指数退避
				boolean retryable = (e instanceof BaseException && ((BaseException) e).isRetryable())
						|| (e.getMessage() != null && ("Too Many Requests".equals(e.getMessage())
								|| e.getMessage().contains("timed out")
								|| e.getMessage().contains("handshake")));
				if (retryable && attempt < maxAttempts - 1) {
					long waitMs = 2000L * (1L << attempt);
					if (e instanceof BaseException && ((BaseException) e).getRetryAfterSeconds() != null) {
						waitMs = ((BaseException) e).getRetryAfterSeconds() * 1000L;
					}
					serverBusyTime = new Date();
					try {
						Thread.sleep(waitMs);
					} catch (InterruptedException ie) {
						Thread.currentThread().interrupt();
						throw e;
					}
					continue;
				}
				throw e;
			} catch (Exception e) {
				// 非 BizException（如 IOException 包装）：视作网络抖动，退避重试一次
				last = new BaseException("网络异常：" + e.getMessage());
				if (attempt < maxAttempts - 1) {
					serverBusyTime = new Date();
					try {
						Thread.sleep(2000L * (1L << attempt));
					} catch (InterruptedException ie) {
						Thread.currentThread().interrupt();
						break;
					}
					continue;
				}
				throw new BaseException("网络异常：" + e.getMessage());
			}
		}
		if (last != null) {
			throw last;
		}
		return null;
	}


	public String amzAdvPut_V2(AmzAdvProfile profile, String url, String jsonparam) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		AmzRegion regionObject = amzAdvAuthService.getRegion(amzadvauth.getRegion());
		url = "https://" + regionObject.getAdvpoint() + "/v2" + url;
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
		try {
			response = HttpClientUtil.putUrl(url, jsonparam, header);
		} catch (BaseException e) {
			e.printStackTrace();
		}
		return response;
	}


	public String amzAdvPut(AmzAdvProfile profile, String url, String jsonparam) {
		AmzAdvAuth amzadvauth =amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		url = "https://" + amzadvauth.getRegionObject().getAdvpoint() + url;
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", amzadvauth.getRegionObject().getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
		try {
			response = HttpClientUtil.putUrl(url, jsonparam, header);
		} catch (BaseException e) {
			e.printStackTrace();
		}
		return response;
	}
	
	public String amzAdvPut(AmzAdvProfile profile, String url, String jsonparam,Map<String, String> headerext) {
		AmzAdvAuth amzadvauth =amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		url = "https://" + amzadvauth.getRegionObject().getAdvpoint() + url;
		Map<String, String> header = new HashMap<String, String>();
		header.putAll(headerext);
		header.put("Amazon-Advertising-API-ClientId", amzadvauth.getRegionObject().getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
		try {
			response = HttpClientUtil.putUrl(url, jsonparam, header);
		} catch (BaseException e) {
			e.printStackTrace();
		}
		return response;
	}

	public String adzAdvInvoicesGet(AmzAdvAuth amzadvauth,AmzAdvProfile profile,String jsonparam) {
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		AmzRegion regionObject = amzAdvAuthService.getRegion(amzadvauth.getRegion());
		String url = "https://" + regionObject.getAdvpoint() + "/invoices";
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
		try {
			response = HttpClientUtil.getUrl(url, header);
		} catch (BaseException e) {
			e.printStackTrace();
		}
		return response;
	}
	
	public String amzAdvGet_V2(AmzAdvProfile profile, String url) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			return null;
		}
		AmzRegion regionObject = amzadvauth.getRegionObject();
 
		if(regionObject == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		url = "https://" + regionObject.getAdvpoint() + "/v2" + url;
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response   =null;
		try {
		         response   = HttpClientUtil.getUrl(url, header);
				} catch (BaseException e) {
					if(e.getMessage()!=null) {
						amzAdvAuthService.checkProfileMessage(profile, e.getMessage());
					}
					handlerBaseException(e);
					if(e.getMessage()!=null && (e.getMessage().contains("HTTP 401 Unauthorized")
							||e.getMessage().contains("Requested recommendation is not available"))) {
						throw new BaseException(e.getMessage());
					}
			}
 
		return response;
	}

	public String amzAdvGet(AmzAdvProfile profile, String url,String contentType) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		AmzRegion regionObject = amzadvauth.getRegionObject();
		url = "https://" + regionObject.getAdvpoint() + url;
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
			try {
				response = HttpClientUtil.getUrl(url, header);
			} catch (BaseException e) {
				if(e.getMessage()!=null) {
					amzAdvAuthService.checkProfileMessage(profile, e.getMessage());
				}
				handlerBaseException(e);
				throw e;
			}
		return response;
	}
	
	public String amzAdvGet(AmzAdvProfile profile, String url) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		AmzRegion regionObject = amzadvauth.getRegionObject();
		final String finalUrl = "https://" + regionObject.getAdvpoint() + url;
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		return executeWithRetry(() -> HttpClientUtil.getUrl(finalUrl, header), amzadvauth, 3);
	}
	
	public String amzAdvGet(AmzAdvProfile profile, String url,Map<String,String> headerExt) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		AmzRegion regionObject = amzadvauth.getRegionObject();
		final String finalUrl = "https://" + regionObject.getAdvpoint() + url;
		Map<String, String> header = new HashMap<String, String>();
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		header.putAll(headerExt);
		return executeWithRetry(() -> HttpClientUtil.getUrl(finalUrl, header), amzadvauth, 3);
	}
	public String amzAdvDelete_V2(AmzAdvProfile profile, String url) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		AmzRegion regionObject = amzadvauth.getRegionObject();
		url = "https://" + regionObject.getAdvpoint() + "/v2" + url;
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
		try {
			response = HttpClientUtil.deleteUrl(url, header);
		} catch (BaseException e) {
			handlerBaseException(e);
		}
		return response;
	}

	public String amzAdvDelete(AmzAdvProfile profile, String url,Map<String,String> headerExt) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		AmzRegion regionObject = amzadvauth.getRegionObject();
		url = "https://" + regionObject.getAdvpoint() + url;
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
		try {
			response = HttpClientUtil.deleteUrl(url, header);
		} catch (BaseException e) {
			handlerBaseException(e);
		}
		return response;
	}

	public String amzAdvDelete(AmzAdvProfile profile, String url) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		AmzRegion regionObject = amzadvauth.getRegionObject();
		url = "https://" + regionObject.getAdvpoint() + url;
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
		try {
			response = HttpClientUtil.deleteUrl(url, header);
		} catch (BaseException e) {
			handlerBaseException(e);
		}
		return response;
	}
	
	public String amzAdvDownload(AmzAdvProfile profile, String url) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		AmzRegion regionObject = amzadvauth.getRegionObject();
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		if (url == null) {
			throw new BaseException("亚马逊还未生成报表，请稍后再试");
		}
		String response = null;
		String responseJson = null;
		try {
			response = HttpClientUtil.getRedirectInfo(url, header);
			if (StringUtil.isEmpty(response))
				return null;
			responseJson = HttpClientUtil.getUrl(response, null);
		} catch (BaseException e) {
			handlerBaseException(e);
		}
		return responseJson;
	}
	

	
	public boolean amzAdvDownloadFile(AmzAdvProfile profile, AmzAdvRequest request, IAmzAdvHttpClientResponseHandler responseHandler) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			request.setLog("无法获取所在站点权限");
			request.setTreatStatus("error");
			return true;
		}
		AmzRegion regionObject = amzadvauth.getRegionObject();
		String contentType ="application/json";
		if(request.getCampaigntype().equals("sp")) {
			  contentType = "application/vnd.createasyncreportrequest.v3+json";
		}
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String url = request.getLocation();
		if(url!=null&&!url.contains("https://offline-report")) {
			try {
				url = HttpClientUtil.getRedirectInfo(url, header);
			} catch (BaseException e) {
				handlerBaseException(e);
				request.setLog("getRedirectInfo异常，"+e.getMessage());
				request.setTreatStatus("error");
				return true;
			}
		}
		if (url == null) {
			request.setLog("localtion为空，无法获取到报表。");
			request.setTreatStatus("error");
			return true;
		}
		if (StringUtil.isNotEmpty(url)) {
			return HttpClientUtil.getGZFileUrl(url, profile, request, responseHandler);
		} 
		return false;
	}

	@Override
	public boolean amzAdvDownloadGZIP(AmzAdvProfile profile, AmzAdvSnapshot record, IAmzAdvSnapshotHandlerService handler) {
			return HttpClientUtil.getGZFileUrl(profile,record,handler);
	}


	public String amzAdvPost_V2(AmzAdvProfile profile, String url, String jsonparam) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		if (amzadvauth == null) {
			throw new BaseException("无法获取所在站点权限");
		}
		AmzRegion regionObject = amzadvauth.getRegionObject();
		if (regionObject == null) {
			throw new BaseException("无法获取所在区域");
		}
		url = "https://" + regionObject.getAdvpoint() + "/v2" + url;
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
				try {
					response = HttpClientUtil.postUrl(url, jsonparam, header);
				} catch (BaseException e) {
					if(e.getMessage()!=null) {
						amzAdvAuthService.checkProfileMessage(profile, e.getMessage());
					}
					handlerBaseException(e);
					throw e;
			    }
		return response;
	}


  
	public String amzAdvPost(AmzAdvProfile profile, String url, String jsonparam,Map<String, String> headerext) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		AmzRegion regionObject =amzadvauth.getRegionObject();
		url = "https://" + regionObject.getAdvpoint() + url;
		Map<String, String> header = new HashMap<String, String>();
		header.putAll(headerext);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
		try {
			response = HttpClientUtil.postUrl(url, jsonparam, header);
		} catch (BaseException e) {
			if(e.getMessage()!=null) {
				amzAdvAuthService.checkProfileMessage(profile, e.getMessage());
			}
			handlerBaseException(e);
			throw e;
		}
	 
		return response;
	}
	
	public String amzAdvPost(AmzAdvProfile profile, String url, String jsonparam) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		AmzRegion regionObject = amzadvauth.getRegionObject();
		url = "https://" + regionObject.getAdvpoint() + url;
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
				try {
					response = HttpClientUtil.postUrl(url, jsonparam, header);
				} catch (BaseException e) {
					if(e.getMessage()!=null) {
						amzAdvAuthService.checkProfileMessage(profile, e.getMessage());
					}
					handlerBaseException(e);
			 
				}
		return response;
	}
 
	public String amzAdvAssetsPost(AmzAdvProfile profile, String url, Map<String, Object> jsonparam) {
		AmzAdvAuth amzadvauth = amzAdvAuthService.getAuth(profile);
		AmzRegion regionObject = amzadvauth.getRegionObject();
		url = "https://" + regionObject.getAdvpoint() + url;
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Disposition", jsonparam.get("fullname").toString());
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		header.put("Authorization", amzadvauth.getAccessToken());
		header.put("Amazon-Advertising-API-Scope", profile.getId().toString());
		String response = null;
		try {
			response = HttpClientUtil.postUrl(url, jsonparam, header);
		} catch (BaseException e) {
			e.printStackTrace();
		}
		return response;
	}

 

}
