package com.wimoor.amazon.auth.service.impl;

import cn.hutool.core.lang.Assert;
import com.amazon.spapi.SellingPartnerAPIAA.LWAAuthorizationCredentials;
import com.amazon.spapi.SellingPartnerAPIAA.LWAException;
import com.amazon.spapi.SellingPartnerAPIAA.ScopeConstants;
import com.amazon.spapi.api.*;
import com.amazon.spapi.client.ApiClient;
import com.amazon.spapi.client.ApiException;
import com.amazon.spapi.model.tokens.CreateRestrictedDataTokenRequest;
import com.amazon.spapi.model.tokens.CreateRestrictedDataTokenResponse;
import com.amazon.spapi.model.tokens.RestrictedResource;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wimoor.amazon.auth.pojo.entity.AmazonAuthority;
import lombok.Setter;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.SocketAddress;
import java.net.URLEncoder;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
@ConfigurationProperties(prefix = "auth")
public class ApiBuildService implements InitializingBean {

	@Setter
	private String appid;
	
    @Setter
    private String accessKeyId;
    
    @Setter
    private String secretKey;
    
    @Setter
    private String clientId;
    
    @Setter
    private String clientSecret;

    @Setter
    private String sandbox;
    
    @Setter
    private String needproxy;
    
    @Setter
    private String redirecturl;
    
    @Override
    public void afterPropertiesSet() {

        Assert.notBlank(clientId, "LWAAuthorizationCredentials clientId为空");
        Assert.notBlank(clientSecret, "LWAAuthorizationCredentials clientSecret为空");
 
    }
    
	public String getAccessKeyId() {
		return accessKeyId;
	}

	public String getSecretKey() {
		return secretKey;
	}

	public String getClientId() {
		return clientId;
	}

	public String getClientSecret() {
		return clientSecret;
	}

	public String getAppid() {
		return appid;
	}

	public String getSandbox() {
		return sandbox;
	}
	
	public String getRedirecturl() {
		return redirecturl;
	}
	
	public final static String endpoint="https://api.amazon.com/auth/o2/token";
 

 

	public LWAAuthorizationCredentials getLWAAuthorizationCredentials(AmazonAuthority auth) {
		if(auth.getClientId()!=null) {
			   LWAAuthorizationCredentials lwaAuthorizationCredentials = LWAAuthorizationCredentials.builder()
			             //申请app后LWA中的clientId
			             .clientId(auth.getClientId().trim())
			             //申请app后LWA中的clientSecret
			             .clientSecret(auth.getClientSecret().trim())
			             //店铺授权时产生的refreshToken或者app自授权生成的
			             .refreshToken(auth.getRefreshToken())
			             .endpoint(endpoint)
			             .build();
			       return lwaAuthorizationCredentials;
		   }else {
			   LWAAuthorizationCredentials lwaAuthorizationCredentials = LWAAuthorizationCredentials.builder()
			             //申请app后LWA中的clientId
			             .clientId(clientId)
			             //申请app后LWA中的clientSecret
			             .clientSecret(clientSecret)
			             //店铺授权时产生的refreshToken或者app自授权生成的
			             .refreshToken(auth.getRefreshToken())
			             .endpoint(endpoint)
			             .build();
			       return lwaAuthorizationCredentials;
		   }
	      
	}
	
	public LWAAuthorizationCredentials getLWAAuthorizationCredentialsWithScope(AmazonAuthority auth,String scope) {
		 if(auth.getClientId()!=null) {
			 LWAAuthorizationCredentials lwaAuthorizationCredentials = LWAAuthorizationCredentials.builder()
		             //申请app后LWA中的clientId
		             .clientId(auth.getClientId())
		             //申请app后LWA中的clientSecret
		             .clientSecret(auth.getClientSecret())
		             .withScope(scope)
		             //店铺授权时产生的refreshToken或者app自授权生成的
		             .endpoint(endpoint)
		             .build();
		       return lwaAuthorizationCredentials;
		 }else {
			 LWAAuthorizationCredentials lwaAuthorizationCredentials = LWAAuthorizationCredentials.builder()
		             //申请app后LWA中的clientId
		             .clientId(clientId)
		             //申请app后LWA中的clientSecret
		             .clientSecret(clientSecret)
		             .withScope(scope)
		             //店铺授权时产生的refreshToken或者app自授权生成的
		             .endpoint(endpoint)
		             .build();
		       return lwaAuthorizationCredentials;
		 }
	       
	}
	
	private String getEndPoint(String region) {
		String endpoint="";
		// sandbox 由 Nacos 的 auth.sandbox 注入（@ConfigurationProperties），不可在此写死，
		// 否则沙箱凭证会打到生产端点被 403 Unauthorized
		if(sandbox!=null&&"true".equals(sandbox)) {
			if("us-east-1".equals(region)) {
				endpoint="https://sandbox.sellingpartnerapi-na.amazon.com";
			}else if("eu-west-1".equals(region)) {
				endpoint="https://sandbox.sellingpartnerapi-eu.amazon.com";
			}else if("us-west-2".equals(region)){
				endpoint="https://sandbox.sellingpartnerapi-fe.amazon.com";
			}
		}else {
			if("us-east-1".equals(region)) {
				endpoint="https://sellingpartnerapi-na.amazon.com";
			}else if("eu-west-1".equals(region)) {
				endpoint="https://sellingpartnerapi-eu.amazon.com";
			}else if("us-west-2".equals(region)){
				endpoint="https://sellingpartnerapi-fe.amazon.com";
			}
		}
		
		return endpoint;
	}
	
	public String getRegion(String awsregion) {
		String region="";
			if("us-east-1".equals(awsregion)) {
				region="NA";
			}else if("eu-west-1".equals(awsregion)) {
				region="EU";
			}else if("us-west-2".equals(awsregion)){
				region="FE";
			}
		return region;
	}
	
	public ReportsApi  getReportsApi(AmazonAuthority auth) {
	                    ReportsApi api = new ReportsApi.Builder()
			                 .lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
			                 .endpoint(getEndPoint(auth.getAWSRegion()))
			                 .rateLimitConfigurationOnRequests(auth)
			                 .build();
	                     return api;
	     }
	
	public ListingsApi  getProductApi(AmazonAuthority auth) {
        ListingsApi api = new ListingsApi.Builder()
	            .lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
	            .endpoint(getEndPoint(auth.getAWSRegion()))
	            .rateLimitConfigurationOnRequests(auth)
	            .build();
		return api;
    }

	/**
	 * 批量拉取当前在售 listing（GET /listings/2021-08-01/items/{sellerId}，不带 sku）。
	 * 现有 SDK 的 ListingsApi 只有按 sku 查单个商品的 getListingsItem，历史 sku 大多已下架返回 404，
	 * 无法发现当前在售商品。此接口一次返回全部在售 listing（含 summaries/attributes/offers/fulfillmentAvailability），
	 * 是补齐图片与售价的正确数据源。
	 *
	 * 复用 SDK 的 ApiClient.buildCall/execute 完成 LWA token 与 SigV4 签名、限流，避免自行实现签名。
	 *
	 * @param auth          授权
	 * @param marketplaceId 站点 ID
	 * @param nextToken     翻页 token，首页传 null
	 * @return 原始响应 JsonObject（items[]/pagination），失败返回 null
	 */
	public JsonObject fetchListingsBatch(AmazonAuthority auth, String marketplaceId, String nextToken) {
		final String METHOD = "fetchListingsBatch";
		try {
			// 不复用 getProductApi：其 rateLimitConfigurationOnRequests(auth) 会对业务 auth
			// 附加限流/代理配置，导致批量接口 sellerId 被判无效。用与单 SKU 相同的 LWA 凭证
			// + 简单限流配置独立构造，行为可预期。
			com.amazon.spapi.SellingPartnerAPIAA.RateLimitConfiguration rlc =
					new com.amazon.spapi.SellingPartnerAPIAA.RateLimitConfiguration() {
						public Double getRateLimitPermit() { return 0.1; }
						public Long getTimeOut() { return 10000L; }
						public String proxyHost() { return null; }
						public Integer proxyPort() { return null; }
					};
			ListingsApi api = new ListingsApi.Builder()
					.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
					.endpoint(getEndPoint(auth.getAWSRegion()))
					.rateLimitConfigurationOnRequests(rlc)
					.build();
			ApiClient client = api.getApiClient();
			// buildCall 不会自动替换路径占位符，需先自行填入真实 sellerId。
			// 与 SDK getListingsItemCall 一致，用 apiClient.escapeString 转义。
			String path = "/listings/2021-08-01/items/" + client.escapeString(auth.getSellerid());
			List<com.amazon.spapi.client.Pair> queryParams = new java.util.ArrayList<com.amazon.spapi.client.Pair>();
			queryParams.addAll(client.parameterToPairs("csv", "marketplaceIds", java.util.Arrays.asList(marketplaceId)));
			queryParams.addAll(client.parameterToPairs("csv", "includedData",
					java.util.Arrays.asList("summaries", "attributes", "offers", "fulfillmentAvailability")));
			queryParams.addAll(client.parameterToPair("pageSize", 20));
			if (nextToken != null && !nextToken.trim().isEmpty()) {
				queryParams.addAll(client.parameterToPair("nextToken", nextToken.trim()));
			}
			List<com.amazon.spapi.client.Pair> headerParams = new java.util.ArrayList<com.amazon.spapi.client.Pair>();
			headerParams.add(new com.amazon.spapi.client.Pair("Accept", "application/json"));
			java.util.Map<String, String> authNamesMap = new java.util.HashMap<String, String>();
			java.util.Map<String, Object> postBodyParams = new java.util.HashMap<String, Object>();
			// 第8个参数为 authNames 名称数组；ListingsApi 全局已配 LWA signer，传空数组即可，
			// 否则会把 "application/json" 当作认证名查找而报 Authentication undefined。
			okhttp3.Call call = client.buildCall(path, "GET", queryParams, headerParams, null,
					authNamesMap, postBodyParams, new String[]{}, null);
			System.out.println(METHOD + ": URL=" + call.request().url().toString());
			// 自己执行 Call 并解析，绕过 ApiClient.execute/handleResponse 对异常响应体的处理差异。
			okhttp3.Response httpResp = call.execute();
			String body = httpResp.body() == null ? null : httpResp.body().string();
			int code = httpResp.code();
			httpResp.close();
			if (code < 200 || code >= 300) {
				System.out.println(METHOD + ": HTTP=" + code + " body=" + (body == null ? "" : body.substring(0, Math.min(500, body.length()))));
				return null;
			}
			if (body == null || body.trim().isEmpty()) {
				return null;
			}
			return new com.google.gson.Gson().fromJson(body, JsonObject.class);
		} catch (Exception e) {
			System.out.println(METHOD + ": 异常 " + e.getClass().getSimpleName() + " " + e.getMessage()
					+ (e instanceof ApiException ? " body=" + ((ApiException) e).getResponseBody() : ""));
			e.printStackTrace();
			return null;
		}
	}
	
	public OrdersV0Api  getOrdersV0Api(AmazonAuthority auth) {
		OrdersV0Api api = new OrdersV0Api.Builder()
            .lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
            .endpoint(getEndPoint(auth.getAWSRegion()))
            .rateLimitConfigurationOnRequests(auth)
            .build();
		    initClient(api.getApiClient());
        return api;
	}
    
	public FeedsApi  getFeedApi(AmazonAuthority auth) {
		  FeedsApi api = new FeedsApi.Builder()
            .lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
            .endpoint(getEndPoint(auth.getAWSRegion()))
            .rateLimitConfigurationOnRequests(auth)
            .build();
			initClient(api.getApiClient());
        return api;
	}
	
	public FbaInboundApi  getInboundApi(AmazonAuthority auth) {
		 FbaInboundApi api = new FbaInboundApi.Builder()
           .lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
           .endpoint(getEndPoint(auth.getAWSRegion()))
           .rateLimitConfigurationOnRequests(auth)
           .build();
		   initClient(api.getApiClient());
          return api;
	}

	public CustomerFeedbackApi  getCustomerFeedbackApi(AmazonAuthority auth) {
		CustomerFeedbackApi api = new CustomerFeedbackApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
				.endpoint(getEndPoint(auth.getAWSRegion()))
				.rateLimitConfigurationOnRequests(auth)
				.build();
		initClient(api.getApiClient());
		return api;
	}

	public FbaOutboundApi  getOutboundApi(AmazonAuthority auth) {
		FbaOutboundApi api = new FbaOutboundApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
				.endpoint(getEndPoint(auth.getAWSRegion()))
				.rateLimitConfigurationOnRequests(auth)
				.build();
		initClient(api.getApiClient());
		return api;
	}

	public AplusContentApi  getAplusContentApi(AmazonAuthority auth) {
		AplusContentApi api = new AplusContentApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
				.endpoint(getEndPoint(auth.getAWSRegion()))
				.rateLimitConfigurationOnRequests(auth)
				.build();
		initClient(api.getApiClient());
		return api;
	}


	public FbaInboundV20240320Api  getInboundV20240320Api(AmazonAuthority auth) {
		FbaInboundV20240320Api api = new FbaInboundV20240320Api.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
				.endpoint(getEndPoint(auth.getAWSRegion()))
				.rateLimitConfigurationOnRequests(auth)
				.build();
		   initClient(api.getApiClient());
         return api;
	}
	
	public FbaInventoryApi  getFbaInventoryApi(AmazonAuthority auth) {
		FbaInventoryApi api = new FbaInventoryApi.Builder()
          .lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
          .endpoint(getEndPoint(auth.getAWSRegion()))
          .rateLimitConfigurationOnRequests(auth)
          .build();
         return api;
	}
	
	public AuthorizationApi  getAuthorizationApiGrantless(AmazonAuthority auth) {
		/*********************Grantless operations**************
		 *  createDestination	POST /notifications/v1/destinations
		 *	deleteDestination	DELETE /notifications/v1/destinations/{destinationId}
		 *	deleteSubscriptionById	DELETE /notifications/v2/subscriptions/{notificationType}/{subscriptionId}
		 *	getDestination	GET /notifications/v1/destinations/{destinationId}
		 *	getDestinations	GET /notifications/v1/destinations
		 *	getSubscriptionById	GET /notifications/v1/subscriptions/{notificationType}/{subscriptionId}
		 *	getAuthorizationCode
		 */
		AuthorizationApi api=new AuthorizationApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentialsWithScope(auth,ScopeConstants.SCOPE_MIGRATION_API))
		        .endpoint(getEndPoint(auth.getAWSRegion()))
		        .rateLimitConfigurationOnRequests(auth)
				.build();
        return api;
	}
	
	public NotificationsApi getNotificationsApiGrantless(AmazonAuthority auth) {
	       NotificationsApi api=new NotificationsApi.Builder()
			.lwaAuthorizationCredentials(getLWAAuthorizationCredentialsWithScope(auth,ScopeConstants.SCOPE_NOTIFICATIONS_API))
	        .endpoint(getEndPoint(auth.getAWSRegion()))
	        .rateLimitConfigurationOnRequests(auth)
			.build();
           return api;
   }
	
	public DefinitionsApi GetDefinitionsApi(AmazonAuthority auth) {
		DefinitionsApi api = new DefinitionsApi.Builder()
			.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
	        .endpoint(getEndPoint(auth.getAWSRegion()))
	        .rateLimitConfigurationOnRequests(auth)
			.build();
		 return api;
	}

	public CatalogApi  getCatalogApi(AmazonAuthority auth) {
		CatalogApi api=new CatalogApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
		        .endpoint(getEndPoint(auth.getAWSRegion()))
		        .rateLimitConfigurationOnRequests(auth)
				.build();
        return api;
	}
	
	public NotificationsApi getNotificationsApi(AmazonAuthority auth) {
		NotificationsApi api=new NotificationsApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
		        .endpoint(getEndPoint(auth.getAWSRegion()))
		        .rateLimitConfigurationOnRequests(auth)
				.build();
		return api;
	}

	public FinancesApi getFinancesApi(AmazonAuthority auth) {
			FinancesApi api=new FinancesApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
		        .endpoint(getEndPoint(auth.getAWSRegion()))
		        .rateLimitConfigurationOnRequests(auth)
				.build();
			    initClient(api.getApiClient());
		  return api;
	 }

	/**
	 * 通过 Finances API listTransactions 反查真实 Seller ID。
	 *
	 * 背景：Amazon 只在 Finances listTransactions 响应的
	 * payload.transactions[].sellingPartnerMetadata.sellingPartnerId 中回传真实卖家 ID（A1/AE 开头 14 位）。
	 * 现有 SDK 的 FinancesApi 只含旧版 listFinancialEvents，不含 2024-06-19 的 listTransactions，
	 * 故此处用 OkHttp 直连：先用 LWA refresh_token 换 access_token，再带 x-amz-access-token 调接口。
	 *
	 * 依赖前提：LWA 应用必须在 SPP 后台批准 Finances 角色，且账户在查询窗口内有交易流水，
	 * 否则接口返回 403 或空交易，本方法返回 null（不抛异常，交由调用方决定是否告警）。
	 *
	 * @param auth         授权记录（提供 clientId/clientSecret/refreshToken/awsRegion）
	 * @param marketplaceId 站点 ID，为空时按区域取默认站点
	 * @return 真实 sellerId；失败或无交易返回 null
	 */
	public String resolveSellerIdByFinances(AmazonAuthority auth, String marketplaceId) {
		final String METHOD = "resolveSellerIdByFinances";
		try {
			// 1) LWA refresh_token -> access_token
			String clientId = auth.getClientId() != null ? auth.getClientId().trim() : this.clientId;
			String clientSecret = auth.getClientSecret() != null ? auth.getClientSecret().trim() : this.clientSecret;
			String refreshToken = auth.getRefreshToken();
			if (clientId == null || clientSecret == null || refreshToken == null) {
				System.out.println(METHOD + ": 凭证不全(clientId/clientSecret/refreshToken)");
				return null;
			}
			String tokenBody = "grant_type=refresh_token"
					+ "&refresh_token=" + URLEncoder.encode(refreshToken, "UTF-8")
					+ "&client_id=" + URLEncoder.encode(clientId, "UTF-8")
					+ "&client_secret=" + URLEncoder.encode(clientSecret, "UTF-8");
			RequestBody tokenReqBody = RequestBody.create(MediaType.parse("application/x-www-form-urlencoded"), tokenBody);
			Request tokenReq = new Request.Builder().url(endpoint).post(tokenReqBody).build();
			OkHttpClient http = new OkHttpClient.Builder()
					.connectTimeout(60, TimeUnit.SECONDS)
					.readTimeout(60, TimeUnit.SECONDS)
					.writeTimeout(60, TimeUnit.SECONDS)
					.build();
			String accessToken;
			try (Response tokenResp = http.newCall(tokenReq).execute()) {
				if (!tokenResp.isSuccessful() || tokenResp.body() == null) {
					System.out.println(METHOD + ": 换token失败 HTTP=" + tokenResp.code());
					return null;
				}
				JsonObject tokenJson = new JsonParser().parse(tokenResp.body().string()).getAsJsonObject();
				JsonElement tokEl = tokenJson.get("access_token");
				if (tokEl == null || tokEl.isJsonNull()) {
					System.out.println(METHOD + ": 换token响应无access_token");
					return null;
				}
				accessToken = tokEl.getAsString();
			}

			// 2) GET /finances/2024-06-19/transactions
			String mid = (marketplaceId == null || marketplaceId.trim().isEmpty())
					? defaultMarketplaceId(auth.getAWSRegion()) : marketplaceId.trim();
			Instant now = Instant.now();
			String postedBefore = DateTimeFormatter.ISO_INSTANT.format(now.minusSeconds(300));
			String postedAfter = DateTimeFormatter.ISO_INSTANT.format(now.minusSeconds(170L * 24 * 3600));
			String url = getEndPoint(auth.getAWSRegion())
					+ "/finances/2024-06-19/transactions?marketplaceIds=" + URLEncoder.encode(mid, "UTF-8")
					+ "&postedAfter=" + URLEncoder.encode(postedAfter, "UTF-8")
					+ "&postedBefore=" + URLEncoder.encode(postedBefore, "UTF-8")
					+ "&maxResultsPerPage=10";
			Request req = new Request.Builder().url(url)
					.addHeader("x-amz-access-token", accessToken)
					.addHeader("Accept", "application/json")
					.addHeader("User-Agent", "wimoor-sellerid-resolver/1.0")
					.get().build();
			try (Response resp = http.newCall(req).execute()) {
				if (!resp.isSuccessful() || resp.body() == null) {
					System.out.println(METHOD + ": Finances调用失败 HTTP=" + resp.code()
							+ "（多为LWA应用未批准Finances角色）");
					return null;
				}
				JsonObject root = new JsonParser().parse(resp.body().string()).getAsJsonObject();
				JsonElement payloadEl = root.get("payload");
				if (payloadEl == null || payloadEl.isJsonNull()) {
					return null;
				}
				JsonArray txs = payloadEl.getAsJsonObject().getAsJsonArray("transactions");
				if (txs == null) {
					return null;
				}
				for (JsonElement txEl : txs) {
					JsonElement mdEl = txEl.getAsJsonObject().get("sellingPartnerMetadata");
					if (mdEl == null || mdEl.isJsonNull()) {
						continue;
					}
					JsonElement spidEl = mdEl.getAsJsonObject().get("sellingPartnerId");
					if (spidEl != null && !spidEl.isJsonNull()
							&& spidEl.getAsString() != null && !spidEl.getAsString().trim().isEmpty()) {
						return spidEl.getAsString().trim();
					}
				}
			}
			System.out.println(METHOD + ": 交易中无sellingPartnerId（账户该窗口可能无交易）");
		} catch (Exception e) {
			System.out.println(METHOD + ": 异常 " + e.getClass().getSimpleName() + " " + e.getMessage());
			e.printStackTrace();
		}
		return null;
	}

	/** 按区域取默认站点（仅用于 Finances 反查 sellerId，账户级字段与站点无关） */
	private String defaultMarketplaceId(String awsRegion) {
		if ("eu-west-1".equals(awsRegion)) {
			return "A1F83G8C2ARO7P"; // amazon.co.uk
		} else if ("us-west-2".equals(awsRegion)) {
			return "A1VC38T7YXB528"; // amazon.co.jp
		}
		return "ATVPDKIKX0DER"; // amazon.com (NA)
	}
	
	public SmallAndLightApi getSmallAndLightApi(AmazonAuthority auth) {
		SmallAndLightApi api=new SmallAndLightApi.Builder()
			.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
	        .endpoint(getEndPoint(auth.getAWSRegion()))
	        .rateLimitConfigurationOnRequests(auth)
			.build();
		    initClient(api.getApiClient());
	  return api;
 }
	
	public TokensApi getTokensApi(AmazonAuthority auth) {
		TokensApi api=new TokensApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
		        .endpoint(getEndPoint(auth.getAWSRegion()))
		        .rateLimitConfigurationOnRequests(auth)
				.build();
		        initClient(api.getApiClient());
        return api;
	}
	

	public SellersApi getSellersApi(AmazonAuthority auth){
		SellersApi api=new SellersApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
		        .endpoint(getEndPoint(auth.getAWSRegion()))
		        .rateLimitConfigurationOnRequests(auth)
				.build();
        return api;
	}

	public ProductPricingApi getProductPricingApi(AmazonAuthority auth){
		ProductPricingApi api=new ProductPricingApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
		        .endpoint(getEndPoint(auth.getAWSRegion()))
		        .rateLimitConfigurationOnRequests(auth)
				.build();
        return api;
	}

	public FeesApi getFeesApi(AmazonAuthority auth){
		FeesApi api=new FeesApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
				.endpoint(getEndPoint(auth.getAWSRegion()))
				.rateLimitConfigurationOnRequests(auth)
				.build();
		return api;
	}

	public MessagingApi getMessageApi(AmazonAuthority auth){
		MessagingApi api=new MessagingApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
				.endpoint(getEndPoint(auth.getAWSRegion()))
				.rateLimitConfigurationOnRequests(auth)
				.build();
		return api;
	}

	public QueriesApi getQueriesApi(AmazonAuthority auth){
		QueriesApi api=new QueriesApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
				.endpoint(getEndPoint(auth.getAWSRegion()))
				.rateLimitConfigurationOnRequests(auth)
				.build();
		return api;
	}

	public UploadsApi getUploadsApi(AmazonAuthority auth){
		UploadsApi api=new UploadsApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
				.endpoint(getEndPoint(auth.getAWSRegion()))
				.rateLimitConfigurationOnRequests(auth)
				.build();
		return api;
	}

	public SolicitationsApi getSolicitationsApi(AmazonAuthority auth){
		SolicitationsApi api=new SolicitationsApi.Builder()
				.lwaAuthorizationCredentials(getLWAAuthorizationCredentials(auth))
		        .endpoint(getEndPoint(auth.getAWSRegion()))
		        .rateLimitConfigurationOnRequests(auth)
				.build();
		        //initClient(api.getApiClient());
        return api;
	}

	private void initClient(ApiClient client) {
        if(needproxy!=null&&needproxy.equals("true")) {
        	SocketAddress address=new InetSocketAddress("127.0.0.1",1080);
            Proxy proxy= new Proxy(Proxy.Type.SOCKS,address);
        }
	}

 
	 public   RestrictedResource buildRestrictedResource(RestrictedResource.MethodEnum method, String path, List<String> dataElements){
	     RestrictedResource resource = buildRestrictedResource(method,path);
	     resource.dataElements(dataElements);
	     return resource;
	 }
	 public   RestrictedResource buildRestrictedResource(RestrictedResource.MethodEnum method, String path){
	     RestrictedResource resource = new RestrictedResource();
	     resource.setMethod(method);
	     resource.setPath(path);
	     return resource;
	 }
	 
	 public   JsonObject getRestrictedData(AmazonAuthority amazonAuthority,String resourcePath,List<String> dataElements) throws ApiException, IOException  {
	          // Initialize a CreateRestrictedDataTokenRequest object that represents the Restricted Data Token request body.
		      RestrictedResource resource = buildRestrictedResource(RestrictedResource.MethodEnum.GET, resourcePath, dataElements);
		     // Make a list of the RestrictedResource objects that will be included in the request to create the RDT.
		     List<RestrictedResource> resourceList = Arrays.asList(resource);
		     // Get an RDT for the list of restricted resources.
		     String restrictedDataToken = getRestrictedDataToken(amazonAuthority,resourceList);
			 Response restrictedRequestResponse  = buildAndExecuteRestrictedRequest(amazonAuthority,resource, restrictedDataToken, null);
		     @SuppressWarnings("deprecation")
		     JsonObject responseBodyJson = new JsonParser().parse(restrictedRequestResponse.body().string()).getAsJsonObject();
			 return responseBodyJson;
	 }
	 
	 public   String getRestrictedDataToken(AmazonAuthority auth,List<RestrictedResource> resourceList) throws ApiException {
	     // Initialize a CreateRestrictedDataTokenRequest object that represents the Restricted Data Token request body.
	     CreateRestrictedDataTokenRequest restrictedDataTokenRequest = new CreateRestrictedDataTokenRequest();
	     // Add a resource list to the CreateRestrictedDataTokenRequest object.
	     restrictedDataTokenRequest.setRestrictedResources(resourceList);

	     try {
	         CreateRestrictedDataTokenResponse response =this.getTokensApi(auth).createRestrictedDataToken(restrictedDataTokenRequest);
	         String restrictedDataToken = response.getRestrictedDataToken();
	         return restrictedDataToken;
	     } catch (ApiException e) {
	         System.out.println(e.getResponseHeaders());  // Capture the response headers when a exception is thrown.
	         throw e;
	     } catch (LWAException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
	     return null;
	 }
	 
	 public   Response buildAndExecuteRestrictedRequest(AmazonAuthority auth,RestrictedResource resource, String restrictedDataToken, RequestBody requestBody) throws IOException {
	     // Construct a request with the specified RestrictedResource, RDT, and RequestBody.
	     Request signedRequest = new Request.Builder()
	             .url(getEndPoint(auth.getAWSRegion()) + resource.getPath())  // Define the URL for the request, based on the endpoint and restricted resource path.
	             .method(resource.getMethod().getValue(), requestBody)  // Define the restricted resource method value, and requestBody, if required by the restricted operation.
	             .addHeader("x-amz-access-token", restrictedDataToken) // Sign the request with the RDT by adding it to the "x-amz-access-token" header.
	             .build(); // Build the request.

	     // Execute the signed request.
		 OkHttpClient.Builder builder = new OkHttpClient.Builder();
		 // 设置连接超时时间为10秒
		 builder.connectTimeout(120000, TimeUnit.SECONDS);

		 // 设置读取超时时间为30秒
		 builder.readTimeout(120000, TimeUnit.SECONDS);

		 // 设置写入超时时间为30秒（如果你需要进行POST或PUT请求，并且需要设置写入超时）
		 builder.writeTimeout(120000, TimeUnit.SECONDS);
	     OkHttpClient okHttpClient = builder.build();
	     Response response = okHttpClient.newCall(signedRequest).execute();
	     return response;
	 }

	
}
