package com.wimoor.amazon.adv.common.service.impl;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSONObject;
import com.wimoor.amazon.adv.api.AdminClientOneFeignManager;
import com.wimoor.amazon.adv.common.dao.AmazonGroupMapper;
import com.wimoor.amazon.adv.common.dao.AmzAdvAuthMapper;
import com.wimoor.amazon.adv.common.dao.AmzAdvProfileMapper;
import com.wimoor.amazon.adv.common.dao.AmzRegionMapper;
import com.wimoor.amazon.adv.common.pojo.*;
import com.wimoor.amazon.adv.common.service.IAmzAdvAuthService;
import com.wimoor.amazon.adv.common.service.IAmzAdvRemindService;
import com.wimoor.amazon.adv.exports.service.IAmzAdvSnapshotHandlerService;
import com.wimoor.amazon.adv.report.service.IAmzAdvReportHandlerService;
import com.wimoor.amazon.adv.utils.HttpClientUtil;
import com.wimoor.amazon.base.BaseService;
import com.wimoor.admin.pojo.dto.SysEmailDTO;
import com.wimoor.common.GeneralUtil;
import com.wimoor.common.mvc.BizException;
import lombok.Setter;
import org.apache.http.client.utils.URLEncodedUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import tk.mybatis.mapper.entity.Example;
import tk.mybatis.mapper.entity.Example.Criteria;
import tk.mybatis.mapper.util.StringUtil;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service("amzAdvAuthService")
@ConfigurationProperties(prefix = "auth")
public class AmzAdvAuthServiceImpl extends BaseService<AmzAdvAuth> implements IAmzAdvAuthService {
	@Resource
	AmzAdvAuthMapper amzAdvAuthMapper;
	@Resource
	AmzAdvProfileMapper amzAdvProfileMapper;
	@Resource
	AmzRegionMapper amzRegionMapper;
	@Resource
	AmazonGroupMapper amazonGroupMapper;
	@Resource
	@Lazy
	IAmzAdvRemindService amzAdvRemindService;
	@Resource
	@Lazy
	IAmzAdvReportHandlerService amzAdvReportHandlerService;
	@Autowired
	@Lazy
	private ThreadPoolTaskExecutor threadPoolTaskExecutor;
	@Autowired
	@Lazy
	IAmzAdvSnapshotHandlerService iAmzAdvSnapshotHandlerService;
	@Resource
	@Lazy
	AdminClientOneFeignManager adminClientOneFeignManager;
	@Setter
	private String redirecturl;
    @Value("${spring.profiles.active}")
    String profile;
	@Autowired
	private CacheManager cacheManager;
	public String getRedirecturl() {
		return redirecturl;
	}


	@Override
	@CacheEvict(value = { "AmzAdvAuthorityCache" }, allEntries = true)
	public synchronized int updateAll(AmzAdvAuth entity) throws BizException {
		return super.updateAll(entity);
	}

	ConcurrentHashMap<String, AmzRegion> regionMap = null;
	
	public List<Map<String, Object>> getAdvDateStatus(String sellerid, String status){
		return amzAdvProfileMapper.getAdvDateStatus(sellerid, status);
	}
	
	public List<Map<String, Object>> getProfileBySellerid(String sellerid){
		return amzAdvProfileMapper.getProfileBySellerid(sellerid);
	}

	public Integer findBindAdvCount(String shopid) {
		return amzAdvAuthMapper.findBindAdvCount(shopid);
	}
	
	public List<Map<String, Object>> getNoBindAdvRegion(String shopid, String groupid) {
		return amzRegionMapper.getNoBindAdvRegion(shopid, groupid);
	}
	
	public AmzRegion getClientIdByRegion(String region) {
		return amzRegionMapper.selectByPrimaryKey(region);
	}

	public List<AmzRegion> getAllRegion() {
		List<AmzRegion> regionList = null;
		if (regionMap != null && !regionMap.values().isEmpty()) {
			Collection<AmzRegion> values = regionMap.values();
			return new ArrayList<AmzRegion>(values);
		} else {
			regionList = amzRegionMapper.selectAll();
			regionMap = new ConcurrentHashMap<String, AmzRegion>();
			for (int i = 0; i < regionList.size(); i++) {
		       regionMap.put(regionList.get(i).getCode(), regionList.get(i));
			}
		}
		return regionList;
	}

	public synchronized AmzRegion getRegion(String region) {
		if (regionMap != null && !regionMap.isEmpty())
			return regionMap.get(region);
		else {
			getAllRegion();
			return regionMap.get(region);
		}
	}

	public AmzAdvAuth getAdvAuth(String groupid, String region) {
		Example example = new Example(AmzAdvAuth.class);
		Criteria crit = example.createCriteria();
		crit.andEqualTo("groupid", groupid);
		crit.andEqualTo("region", region);
		crit.andEqualTo("disable", false);
		crit.andIsNotNull("refreshToken");
		List<AmzAdvAuth> list = this.selectByExample(example);
		if (list.size() > 0)
			return list.get(0);
		return null;
	}

	public AmzAdvAuth getAdvAuthDisable(String groupid, String region) {
		Example example = new Example(AmzAdvAuth.class);
		Criteria crit = example.createCriteria();
		crit.andEqualTo("groupid", groupid);
		crit.andEqualTo("region", region);
		crit.andIsNotNull("refreshToken");
		List<AmzAdvAuth> list = this.selectByExample(example);
		if (list.size() > 0)
			return list.get(0);
		return null;
	}

	

	public AmzAdvAuth generateToken(String groupid, String region) {
		AmzAdvAuth advauth = getAdvAuth(groupid, region);
		return generateToken(advauth);
	}

	
	public AmzAdvAuth generateToken(AmzAdvAuth advauth) {
		if (advauth != null) {
			long diff = new Date().getTime() - advauth.getOpttime().getTime();
			if (diff / (1000 * 60 * 55) >= 1) {
				return this.refreshToken(advauth);
			} else {
				return advauth;
			}
		}
		return null;
	}

	/**
	 * 按区域选择 LWA 换 token 端点（官方文档 1.3）：
	 * NA=api.amazon.com，EU=api.amazon.co.uk，FE=api.amazon.co.jp。
	 * 未知区域回退 NA，保持向后兼容。
	 */
	private String getTokenUrl(String region) {
		if ("EU".equalsIgnoreCase(region)) {
			return "https://api.amazon.co.uk/auth/o2/token";
		} else if ("FE".equalsIgnoreCase(region)) {
			return "https://api.amazon.co.jp/auth/o2/token";
		}
		return "https://api.amazon.com/auth/o2/token";
	}

	public AmzAdvAuth refreshToken(AmzAdvAuth advauth) {
		// 365 天到期守卫（文档 3.5）：2026-07-30 后签发的广告 scope refresh token 365 天到期。
		// createtime 近似签发时间；接近到期时打告警日志，提示重新走授权（token rotation）。
		warnIfRefreshTokenNearExpiry(advauth);
		AmzRegion regionObject = this.getRegion(advauth.getRegion());
		String url = getTokenUrl(advauth.getRegion());
		Map<String, String> header = new HashMap<String, String>();
		header.put("X-Requested-With", "XMLHttpRequest");
		header.put("Content-Type", URLEncodedUtils.CONTENT_TYPE);
		if (advauth != null) {
			Map<String, String> map = new HashMap<String, String>();
			map.put("grant_type", "refresh_token");
			map.put("client_id", regionObject.getClientId());
			map.put("client_secret", regionObject.getClientSecret());
			map.put("refresh_token", advauth.getRefreshToken());
			advauth.setOpttime(new Date());
			String response = null;
			 try {
					response = HttpClientUtil.postUrl(url, map, header, URLEncodedUtils.CONTENT_TYPE);
				} catch (Exception e) {
					e.printStackTrace();
					if(e.getMessage()!=null&&e.getMessage().contains("invalid_grant")) {
						advauth.setDisable(true);
					}
					advauth.setDisableTime(new Date());
					this.updateNotNull(advauth);
					throw new BizException("亚马逊授权获取失败"+advauth.getId());
				} 
			if (StringUtil.isNotEmpty(response)) {
				com.alibaba.fastjson.JSONObject a = com.alibaba.fastjson.JSON.parseObject(response);
				Object access_token = a.get("access_token");
				if (access_token != null){
					advauth.setAccessToken(access_token.toString());
				}
				// refresh token rotation：亚马逊可能返回新的 refresh_token，写回以续期
				Object newRefresh = a.get("refresh_token");
				if (newRefresh != null && StringUtil.isNotEmpty(newRefresh.toString())
						&& !newRefresh.toString().equals(advauth.getRefreshToken())) {
					advauth.setRefreshToken(newRefresh.toString());
				}
				advauth.setDisableTime(null);
				this.updateAll(advauth);
				return advauth;
			}
		}
		return null;
	}

	/**
	 * refresh token 到期诊断（文档 3.5）：返回授权年龄天数与是否临近 365 天到期。
	 * createtime 近似签发时间；2026-07-30 之后签发的广告 scope token 365 天到期。
	 * 供前端/运维提示广告主重新授权（token rotation）。
	 */
	public Map<String, Object> getRefreshTokenExpiry(AmzAdvAuth advauth) {
		Map<String, Object> info = new HashMap<String, Object>();
		if (advauth == null || advauth.getCreatetime() == null) {
			info.put("ageDays", null);
			info.put("nearExpiry", false);
			return info;
		}
		long ageMs = new Date().getTime() - advauth.getCreatetime().getTime();
		long ageDays = ageMs / (1000L * 60 * 60 * 24);
		info.put("ageDays", ageDays);
		info.put("nearExpiry", ageDays >= 330); // 提前 35 天提醒
		return info;
	}

	/** 授权到期邮件节流：同一授权 30 天内只提醒一次，避免每次刷新都发邮件 */
	private static final Map<String, Long> TOKEN_EXPIRY_NOTIFIED = new ConcurrentHashMap<String, Long>();
	private static final long TOKEN_NOTIFY_INTERVAL_MS = 30L * 24 * 60 * 60 * 1000;

	private void warnIfRefreshTokenNearExpiry(AmzAdvAuth advauth) {
		Map<String, Object> info = getRefreshTokenExpiry(advauth);
		if (Boolean.TRUE.equals(info.get("nearExpiry")) && advauth != null) {
			String authId = String.valueOf(advauth.getId());
			long now = System.currentTimeMillis();
			Long last = TOKEN_EXPIRY_NOTIFIED.get(authId);
			if (last != null && now - last < TOKEN_NOTIFY_INTERVAL_MS) {
				return;
			}
			System.err.println("[ADV-TOKEN-EXPIRY-WARN] 广告授权 refresh token 临近 365 天到期，请重新授权。authId="
					+ authId + ", ageDays=" + info.get("ageDays"));
			TOKEN_EXPIRY_NOTIFIED.put(authId, now);
			// 异步发给公司管理员邮箱，失败不影响换 token 主链路
			try {
				final String companyId = advauth.getShopid();
				final String subject = "【广告授权到期提醒】refresh token 即将到期";
				final String content = "广告授权（authId=" + authId + "，站点=" + advauth.getRegion()
						+ "）的 refresh token 已使用 " + info.get("ageDays") + " 天，临近 365 天到期，请尽快重新授权以避免广告数据中断。";
				if (threadPoolTaskExecutor != null && companyId != null) {
					threadPoolTaskExecutor.execute(() -> {
						try {
							SysEmailDTO dto = new SysEmailDTO();
							dto.setToCompany(companyId);
							dto.setSubject(subject);
							dto.setContent(content);
							adminClientOneFeignManager.sendBoss(dto);
						} catch (Exception ex) {
							System.err.println("[ADV-TOKEN-EXPIRY-MAIL-FAIL] " + ex.getMessage());
						}
					});
				}
			} catch (Exception ex) {
				System.err.println("[ADV-TOKEN-EXPIRY-MAIL-FAIL] " + ex.getMessage());
			}
		}
	}

	@CacheEvict(value = { "amzAdvProfileCache"  ,"AmzAdvAuthorityCache"}, allEntries = true)
	public String captureAmzAdvAuthByCode(String code, String region, String groupid) {
		String url = getTokenUrl(region);
		String redirect_uri = this.getRedirecturl();
		AmzRegion regionObject = amzRegionMapper.selectByPrimaryKey(region);
		Map<String, String> map = new HashMap<String, String>();
		Map<String, String> header = new HashMap<String, String>();
		header.put("X-Requested-With", "XMLHttpRequest");
		header.put("charset", "UTF-8");
		header.put("Content-Type", URLEncodedUtils.CONTENT_TYPE);
		map.put("grant_type", "authorization_code");
		map.put("client_id", regionObject.getClientId().trim());
		map.put("client_secret", regionObject.getClientSecret().trim());
		map.put("code", code);
		map.put("redirect_uri", redirect_uri);
		String response  = HttpClientUtil.postUrl(url, map, header, URLEncodedUtils.CONTENT_TYPE);
		if (response != null) {
			AmazonGroup group = amazonGroupMapper.selectByPrimaryKey(groupid);
			com.alibaba.fastjson.JSONObject item = com.alibaba.fastjson.JSON.parseObject(response);
			AmzAdvAuth advauth = new AmzAdvAuth();
			if(item==null) {
				throw  new BizException( "绑定处理---------未找到授权信息");
			}
			advauth.setAccessToken(item.getString("access_token"));
			advauth.setRefreshToken(item.getString("refresh_token"));
			advauth.setTokenType(item.getString("token_type"));
			advauth.setCode(code);
			advauth.setShopid(group.getShopid());
			advauth.setCreator(group.getCreator());
			advauth.setCreatetime(new Date());
			advauth.setGroupid(groupid);
			advauth.setOpttime(new Date());
			advauth.setRegion(region);
			advauth.setDisable(false);
			advauth.setDisableTime(null);
			AmzAdvAuth old = getAdvAuthDisable(groupid, region);
			if (old == null) {
				advauth.setCreatetime(advauth.getOpttime());
				this.save(advauth);
				captureProfiles(groupid, region);
				return "绑定成功";
			} else {
				advauth.setId(old.getId());
				this.updateAll(advauth);
				captureProfiles(groupid, region);
				return "绑定成功";
			}
		}else {
			throw  new BizException( "绑定处理---------获取授权信息失败");
		}
	}

	/**
	 * 不走 OAuth 交互，直接用 LWA 三件套绑定广告授权（适配直销广告主自己授权自己）：
	 * 凭证落库 -> 调用 refreshToken 换取 access_token -> 抓取 profile。
	 * clientId/clientSecret 由用户提供，按区域写入 t_amz_region 并刷新 regionMap 缓存，
	 * 保证同一 LWA 应用签发的 refresh token 用同源凭证换 token。
	 */
	@Override
	@CacheEvict(value = { "amzAdvProfileCache", "AmzAdvAuthorityCache" }, allEntries = true)
	public synchronized String saveByRefreshToken(String groupid, String region, String refreshToken,
			String clientId, String clientSecret) {
		if (StringUtil.isEmpty(groupid) || StringUtil.isEmpty(region) || StringUtil.isEmpty(refreshToken)) {
			throw new BizException("店铺、区域、refresh token 均不能为空");
		}
		if (StringUtil.isEmpty(clientId) || StringUtil.isEmpty(clientSecret)) {
			throw new BizException("LWA Client Id 与 Client Secret 均不能为空");
		}
		AmzRegion regionObject = amzRegionMapper.selectByPrimaryKey(region);
		if (regionObject == null) {
			throw new BizException("区域 " + region + " 未在 t_amz_region 配置，请先补充区域端点配置");
		}
		// 直销广告主凭证按区域落库，并同步刷新缓存（refreshToken/getRegion 走 regionMap）
		regionObject.setClientId(clientId.trim());
		regionObject.setClientSecret(clientSecret.trim());
		amzRegionMapper.updateByPrimaryKeySelective(regionObject);
		if (regionMap != null && regionMap.containsKey(region)) {
			regionMap.put(region, regionObject);
		}
		AmazonGroup group = amazonGroupMapper.selectByPrimaryKey(groupid);
		if (group == null) {
			throw new BizException("店铺组不存在: " + groupid);
		}
		AmzAdvAuth advauth = getAdvAuthDisable(groupid, region);
		// 必须在调用任何 getId() 之前记录是否新记录：BaseObject.getId() 在 id 为空时会自动生成 id，
		// 若用 advauth.getId()==null 判断，判断动作本身已生成 id，导致新记录永远走 updateAll（影响0行）而无法 insert。
		boolean isNewAuth = (advauth == null);
		if (advauth == null) {
			advauth = new AmzAdvAuth();
			advauth.setCreatetime(new Date());
		}
		advauth.setRefreshToken(refreshToken);
		advauth.setTokenType("bearer");
		advauth.setShopid(group.getShopid());
		advauth.setCreator(group.getCreator());
		advauth.setGroupid(groupid);
		advauth.setRegion(region);
		advauth.setOpttime(new Date());
		advauth.setDisable(false);
		advauth.setDisableTime(null);
		if (isNewAuth) {
			this.save(advauth);
		} else {
			this.updateAll(advauth);
		}
		// 用 refresh token 换取 access token（内部会更新 accessToken 并落库）
		refreshToken(advauth);
		captureProfiles(groupid, region);
		return "绑定成功";
	}

	@CacheEvict(value = { "AmzAdvAuthorityCache" }, allEntries = true)
	public void createProfiles(String groupid, String region, String country) {
		AmzRegion regionObject = amzRegionMapper.selectByPrimaryKey(region);
		// String url="https://"+regionObject.getAdvpoint()+"/v1/profiles/register";
		String url = "https://" + regionObject.getAdvpoint() + "/testAccounts";
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		AmzAdvAuth advauth = generateToken(groupid, region);
		if (advauth != null) {
			header.put("Authorization", advauth.getAccessToken());
			advauth.setOpttime(new Date());
			Map<String, String> data = new HashMap<String, String>();
			data.put("countryCode", country);
			try {
			 String response = HttpClientUtil.putUrl(url, data, header, contentType);
			 System.out.println(response);
			} catch (BaseException e) {
				e.printStackTrace();
			}
		}
	}

	public void createBrand(String groupid, String region, String country, String brand) {
		AmzRegion regionObject = amzRegionMapper.selectByPrimaryKey(region);
		// String url="https://"+regionObject.getAdvpoint()+"/v1/profiles/register";
		String url = "https://" + regionObject.getAdvpoint() + "/v2/profiles/registerBrand";
		String contentType = "application/json";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", contentType);
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		AmzAdvAuth advauth = generateToken(groupid, region);
		if (advauth != null) {
			header.put("Authorization", advauth.getAccessToken());
			advauth.setOpttime(new Date());
			Map<String, String> data = new HashMap<String, String>();
			data.put("countryCode", country);
			data.put("brand", brand);
			try {
				HttpClientUtil.putUrl(url, data, header, contentType);
			} catch (BaseException e) {
				e.printStackTrace();
			}
		}
	}
	
	@CacheEvict(value = { "amzAdvProfileCache"  ,"AmzAdvAuthorityCache"}, allEntries = true)
	public String captureProfiles(String groupid, String region) {
		AmzRegion regionObject = amzRegionMapper.selectByPrimaryKey(region);
		String url = "https://" + regionObject.getAdvpoint() + "/v2/profiles";
		Map<String, String> header = new HashMap<String, String>();
		header.put("Content-Type", "application/json");
		header.put("Amazon-Advertising-API-ClientId", regionObject.getClientId());
		final AmzAdvAuth advauth = generateToken(groupid, region);
		if (advauth != null) {
			header.put("Authorization", advauth.getAccessToken());
			advauth.setOpttime(new Date());
			String response = null;
			try {
				response = HttpClientUtil.getUrl(url, header);
			} catch (BaseException e) {
				e.printStackTrace();
			}
			if (StringUtil.isNotEmpty(response)) {
				com.alibaba.fastjson.JSONArray a = com.alibaba.fastjson.JSON.parseArray(response);
				if (a != null && a.size() > 0) {
					final List<AmzAdvProfile> addList = new ArrayList<AmzAdvProfile>();
					for (int i = 0; i < a.size(); i++) {
						com.alibaba.fastjson.JSONObject item = a.getJSONObject(i);
						BigInteger profileId = item.getBigInteger("profileId");
						String countryCode = item.getString("countryCode");
						String currencyCode = item.getString("currencyCode");
						String timezone = item.getString("timezone");
						BigDecimal dailyBudget = item.getBigDecimal("dailyBudget");

						JSONObject accountInfo = item.getJSONObject("accountInfo");
						String sellerid = accountInfo.getString("id");
						String marketplaceid = accountInfo.getString("marketplaceStringId");
						String type = accountInfo.getString("type");

						AmzAdvProfile amzAdvProfile = new AmzAdvProfile();
						amzAdvProfile.setId(profileId);
						amzAdvProfile.setCountrycode(countryCode);
						amzAdvProfile.setCurrencycode(currencyCode);
						amzAdvProfile.setMarketplaceid(marketplaceid);
						amzAdvProfile.setSellerid(sellerid);
						amzAdvProfile.setAdvauthid(advauth.getId());
						amzAdvProfile.setTimezone(timezone);
						amzAdvProfile.setOpttime(new Date());
						amzAdvProfile.setErrorDay(null);
						amzAdvProfile.setErrorLog(null);
						amzAdvProfile.setType(type);
						amzAdvProfile.setDailyBudget(dailyBudget);
						if (amzAdvProfileMapper.existsWithPrimaryKey(profileId)) {
							AmzAdvProfile oldprofile = amzAdvProfileMapper.selectByPrimaryKey(profileId);
							if(!oldprofile.getAdvauthid().equals(advauth.getId())) {
								amzAdvAuthMapper.deleteByPrimaryKey(oldprofile.getAdvauthid());
							}
							amzAdvProfileMapper.updateByPrimaryKey(amzAdvProfile);
						} else { 
							amzAdvProfileMapper.insert(amzAdvProfile);
							addList.add(amzAdvProfile);
						}
						
					}
					 Thread thread = new Thread(new Runnable() {
							public void run() {
								for (AmzAdvProfile item : addList) {
									iAmzAdvSnapshotHandlerService.requestStoreBrand(item);
								}
							}
						});
						threadPoolTaskExecutor.execute(thread);
					return response;
				}
			}
		}
		return "error";
	}
	@Cacheable(value = "amzAdvProfileCache", key = "#amzAdvAuth.id")
	public List<AmzAdvProfile> getAmzAdvProfile(AmzAdvAuth amzAdvAuth) {
		Example example = new Example(AmzAdvProfile.class);
		Criteria crit = example.createCriteria();
		crit.andEqualTo("advauthid", amzAdvAuth.getId());
 		List<AmzAdvProfile> list = amzAdvProfileMapper.selectByExample(example);
		for (AmzAdvProfile item : list) {
			item.setAdvAuth(amzAdvAuth);
		}
		return list;
	}

	@Cacheable(value = "amzAdvProfileCache", key = "#profileid")
	public AmzAdvProfile getAmzAdvProfileByKey(BigInteger profileid) {
		AmzAdvProfile profile = amzAdvProfileMapper.selectByPrimaryKey(profileid);
		AmzAdvAuth auth = this.getAuth(profile);
		if (auth != null)
			return profile;
		return null;
	}

	public List<Map<String, Object>> getSelleridBygroup(String groupid) {
		return amzAdvProfileMapper.getSelleridBygroup(groupid);
	}

    public void checkProfileMessage(AmzAdvProfile profile,String msg) {
    	if(msg==null) {
    		if(profile.getErrorDay()!=null) {
    			profile.setErrorDay(null);
    			profile.setErrorLog("");
    			amzAdvProfileMapper.updateByPrimaryKey(profile);
    		}
    		return ;
    	}
    	if(msg.contains("Vendor not found")
		   ||msg.contains("No matching advertiser found for scope")
					) {
    		profile.setErrorDay(new Date());
    		profile.setErrorLog(msg);
    		amzAdvProfileMapper.updateByPrimaryKey(profile);
			}
		if(msg.contains("Unauthorized")
				||msg.contains("Not authorized to access scope")
		){
			   Cache cache = cacheManager.getCache("AmzAdvAuthorityCache");
			if (cache != null) {
				// 2. 根据键（用户ID）显式地清除缓存
				cache.evict(profile.getId());
			}
		}
     
    }
    


	@Cacheable(value = "AmzAdvAuthorityCache", key = "#profile.id")
	public AmzAdvAuth getAuth(AmzAdvProfile profile) {
		if (profile == null) {
				throw new BaseException("无法获取所在站点权限");
		}
		if (profile.getAdvAuth() != null&& StrUtil.isNotBlank(profile.getAdvAuth().getAccessToken())) {
			AmzAdvAuth amzadvauth = profile.getAdvAuth();
			AmzRegion regionObject = this.getRegion(amzadvauth.getRegion());
			amzadvauth.setRegionObject(regionObject);
		    if(GeneralUtil.distanceOfHour(amzadvauth.getOpttime(),new Date())>=1){
				this.refreshToken(amzadvauth);
			}
			return profile.getAdvAuth();
		}
		else {
			AmzAdvAuth amzadvauth = this.selectByKey(profile.getAdvauthid());
			if (amzadvauth==null || amzadvauth.getDisable()) {
			     throw new BaseException("无法获取所在站点权限");
			}
			if(amzadvauth.getDisableTime()!=null&&GeneralUtil.distanceOfHour(amzadvauth.getDisableTime(), new Date())<2) {
				 throw new BizException("授权异常");
			}
			AmzRegion regionObject = this.getRegion(amzadvauth.getRegion());
			amzadvauth.setRegionObject(regionObject);
			if(GeneralUtil.distanceOfHour(amzadvauth.getOpttime(),new Date())>=1){
				this.refreshToken(amzadvauth);
			}
			profile.setAdvAuth(amzadvauth);
			return amzadvauth;
		}
		
	}

	

	@Cacheable(value = "AmzAdvAuthorityCache", key = "#groupid")
	public List<Map<String, Object>> getProfileByGroup(String groupid) {
		if (StringUtil.isNotEmpty(groupid)) {
			List<Map<String, Object>> list = amzAdvAuthMapper.selectProfileByGroup(groupid);
			return list;
		} else {
			return null;
		}
	}

	public Map<String, Object> getProfileByGroupAndmarkplace(String groupid, String marketplaceid,String profileid) {
		return amzAdvAuthMapper.getProfileByGroupAndmarkplace(groupid, marketplaceid,profileid);
	}

	public List<Marketplace> getRegionByAdvGroup(String shopid, String advgroupid) {
		List<Marketplace> list = amzAdvAuthMapper.getRegionByAdvgroup(shopid, advgroupid);
		return list;
	}

	public List<AmzAdvProfile> getProfileIdByGroup(String shopid, String advgroupid) {
		List<AmzAdvProfile> list = amzAdvAuthMapper.getProfileIdByGroup(shopid, advgroupid);
		return list;
	}

	@Cacheable(value = "amzAdvProfileCache", key = "#id")
	public List<AmzAdvProfile> getProfileByAuth(String id) {
		Example example = new Example(AmzAdvProfile.class);
		Criteria crit = example.createCriteria();
		crit.andEqualTo("advauthid", id);
		List<AmzAdvProfile> list = amzAdvProfileMapper.selectByExample(example);
		return list;
	}

	public List<Map<String, Object>> findAmzAdvAuthWithDisable() {
		return amzAdvAuthMapper.findAmzAdvAuthWithDisable();
	}

	@CacheEvict(value = { "AmzAdvAuthorityCache"}, allEntries = true)
	public void deleteAmzAdvAuthDateWithDisable() {
		List<Map<String, Object>> listMap = findAmzAdvAuthWithDisable();
		if (listMap != null && listMap.size() > 0) {
			for (Map<String, Object> map : listMap) {
				String sellerId = map.get("sellerId").toString();
				try {
					BigInteger profileid = (BigInteger) map.get("profileid");
					amzAdvAuthMapper.deleteAdventDateForProfileId(profileid);
					amzAdvAuthMapper.deleteAdventDateForSellerId(sellerId);
					amzAdvAuthMapper.deleteByPrimaryKey(map.get("authid"));
				}catch(Exception e) {
					e.printStackTrace();
					continue;
				}
			}
		}
	}

	@CacheEvict(value = { "AmzAdvAuthorityCache"}, allEntries = true)
	public Map<String, Object> updateAmzAdvAuthForDisable(String id) {
		Map<String, Object> map = new HashMap<String, Object>();
		AmzAdvAuth amzAdvAuth = amzAdvAuthMapper.selectByPrimaryKey(id);
		if (amzAdvAuth == null) {
			map.put("msg", "该广告店铺不存在！");
			map.put("code", "error");
		} else {
			amzAdvAuth.setDisable(true);
			amzAdvAuth.setDisableTime(new Date());
			amzAdvAuthMapper.updateByPrimaryKey(amzAdvAuth);
			List<AmzAdvProfile> list = getProfileByAuth(amzAdvAuth.getId());
			if (list != null && list.size() > 0) {
				for (AmzAdvProfile amzAdvProfile : list) {
					amzAdvRemindService.deleteReminForProfileId(amzAdvProfile.getId());
				}
			}
			map.put("msg", "广告店铺授权已经停用！");
			map.put("code", "success");
		}
		return map;
	}
	
	@CacheEvict(value = { "AmzAdvAuthorityCache" }, allEntries = true)
	public int updateAdvAuthDisable(Map<String, Object> map) {
		return amzAdvAuthMapper.updateAdvAuthDisable(map);
	}

	@CacheEvict(value = { "AmzAdvAuthorityCache" }, allEntries = true)
	public int updateAdvAuthUndisable(String groupid, String region) {
		AmzAdvAuth auth = getAdvAuthDisable(groupid,region);
		auth.setDisable(false);
		return this.updateAll(auth);
	}




	@Override
	@Cacheable(value = "AmzAdvAuthorityCache#6000")
	public List<AmzAdvAuth> list() {
		// TODO Auto-generated method stub
		Example query=new Example(AmzAdvAuth.class);
		Criteria crit = query.createCriteria();
		crit.andEqualTo("disable", Boolean.FALSE);
		return this.amzAdvAuthMapper.selectByExample(query);
	}

	@Override
	@Cacheable(value = "AmzAdvAuthorityCache#6000")
	public AmzAdvAuth selectByKey(Object key) {
		// TODO Auto-generated method stub
		return super.selectByKey(key);
	}

	@Override
	@CacheEvict(value = { "AmzAdvAuthorityCache" }, allEntries = true)
	public int save(AmzAdvAuth entity) throws BizException {
		// TODO Auto-generated method stub
		return super.save(entity);
	}


	@Override
	@CacheEvict(value = { "AmzAdvAuthorityCache" }, allEntries = true)
	public int updateNotNull(AmzAdvAuth entity) throws BizException {
		// TODO Auto-generated method stub
		return super.updateNotNull(entity);
	}


	@Override
	public List<AmzAdvAuth> selectNotDisableList() {
		// TODO Auto-generated method stub
		return amzAdvAuthMapper.selectNotDisableList();
	}

	@Override
	public List<AmzAdvAuth> selectLastAuthList(String ftype) {
		return amzAdvAuthMapper.selectLastAuthList(ftype);
	}


}
