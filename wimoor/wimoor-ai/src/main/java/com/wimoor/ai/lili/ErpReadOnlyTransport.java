package com.wimoor.ai.lili;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.wimoor.ai.lili.Ports.McpTransport;
import com.wimoor.ai.lili.Ports.ToolNotDispatchedException;

/**
 * ERP 只读数据 transport（条条 ERP 迁移补齐）。
 *
 * <p>把现有 ERP 的只读查询 API 暴露为 MCP 工具：内部用调度账号(默认 1/1)登录本机网关拿
 * jsessionid，缓存 30 分钟，再带登录态调用 /amazon 与 /amazonadv 的现成查询端点。
 * 只读取、不写库、不改 ERP 业务逻辑与数据契约；返回值只取 Result.data，统一传输层，
 * 不把 userinfo/session 等凭证字段透传给工具结果。
 *
 * <p>可被 RuntimeTools 作为 {@link com.wimoor.ai.lili.RuntimeTools.ProviderId#ERP}
 * provider 挂载，工具名带 erp__ 前缀。所有工具 annotations.readOnlyHint=true。
 */
public final class ErpReadOnlyTransport implements McpTransport {

    private static final long TOKEN_TTL_MS = 30L * 60 * 1000;
    private static final int MAX_ROWS = 50;

    private final String gateway;
    private final String account;
    private final String password;
    private final HttpClient http;
    private final ObjectMapper mapper = new ObjectMapper();
    private final AtomicReference<String> token = new AtomicReference<>("");
    private volatile long tokenExpireAt = 0;

    public ErpReadOnlyTransport(String gateway, String account, String password) {
        this.gateway = trimTrailingSlash(gateway == null || gateway.isEmpty() ? "http://127.0.0.1:8080" : gateway);
        this.account = account == null || account.isEmpty() ? "1" : account;
        this.password = password == null || password.isEmpty() ? "1" : password;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    private static String trimTrailingSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }

    /** 工具注册清单：全部 readOnlyHint=true。 */
    @Override
    public List<Map<String, Object>> listTools() {
        List<Map<String, Object>> tools = new ArrayList<>();
        tools.add(tool("ads_profiles",
            "列出店铺的广告授权站点（profile）。返回每个 profile 的 id/countrycode/marketplaceid/currencycode；id 即其他广告工具所需的 profileid。需要 groupid。只读。",
            new String[]{"groupid"}));
        tools.add(tool("ads_campaign_summary",
            "读取亚马逊广告活动汇总指标（曝光/点击/花费/订单/销售额/ACOS）。必填 groupid、profileid(由 ads_profiles 的 id 获得)、fromDate、endDate(YYYY-MM-DD)；campaignType(sp/sb/sd) 可选。只读，不改动广告。",
            new String[]{"groupid", "profileid", "fromDate", "endDate"}, "campaignType"));
        tools.add(tool("ads_campaign_list",
            "读取广告活动列表。必填 groupid、profileid、fromDate、endDate；campaignType、name、current、size 可选。只读。",
            new String[]{"groupid", "profileid", "fromDate", "endDate"}, "campaignType", "name", "current", "size"));
        tools.add(tool("ads_adgroup_summary",
            "读取广告组汇总指标。必填 groupid、profileid、fromDate、endDate；campaignType 可选。只读。",
            new String[]{"groupid", "profileid", "fromDate", "endDate"}, "campaignType"));
        tools.add(tool("ads_keyword_list",
            "读取关键词列表与表现。必填 groupid、profileid、fromDate、endDate；campaignType、name、current、size 可选。只读。",
            new String[]{"groupid", "profileid", "fromDate", "endDate"}, "campaignType", "name", "current", "size"));
        tools.add(tool("product_list",
            "读取 ERP 商品资料清单（SKU/ASIN/标题/站点）。需要 groupid；marketplaceid、search、current、size 可选。只读。",
            new String[]{"groupid"}, "marketplaceid", "search", "current", "size"));
        tools.add(tool("product_pageviews",
            "读取商品 7 日访问量与转化率（sessions/unitSessionPercentage）。需要 groupid、marketplaceid；search、日期可选。只读。",
            new String[]{"groupid", "marketplaceid"}, "search", "startDate", "endDate", "current", "size"));
        tools.add(tool("product_inventory",
            "读取 FBA 可售库存。需要 groupid、marketplaceid、skuStr；只读。",
            new String[]{"groupid", "marketplaceid", "skuStr"}));
        return tools;
    }

    private Map<String, Object> tool(String name, String description, String[] required, String... optional) {
        ObjectNode schema = mapper.createObjectNode();
        schema.put("type", "object");
        ObjectNode props = schema.putObject("properties");
        for (String r : required) props.putObject(r).put("type", "string");
        for (String o : optional) props.putObject(o).put("type", "string");
        ArrayNode req = schema.putArray("required");
        for (String r : required) req.add(r);
        Map<String, Object> annotations = new LinkedHashMap<>();
        annotations.put("readOnlyHint", true);
        annotations.put("destructiveHint", false);
        annotations.put("idempotentHint", true);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("description", description);
        m.put("inputSchema", mapper.convertValue(schema, Map.class));
        m.put("annotations", annotations);
        return m;
    }

    @Override
    public Object callTool(String name, Map<String, Object> args, Map<String, Object> schema) {
        if (args == null) args = new LinkedHashMap<>();
        try {
            String sid = ensureToken();
            switch (name) {
                case "ads_profiles":
                    return get(sid, "/amazonadv/api/v1/advReport/getProfileIdByGroup",
                        "advgroupid=" + enc(args.get("groupid")));
                case "ads_campaign_summary":
                    return post(sid, "/amazonadv/api/v1/advCampaignManager/getSumCampaign", adsQuery(args));
                case "ads_campaign_list":
                    return post(sid, "/amazonadv/api/v1/advCampaignManager/getCampaignList", adsQuery(args));
                case "ads_adgroup_summary":
                    return post(sid, "/amazonadv/api/v1/advAdgroupManager/getSumAdGroup", adsQuery(args));
                case "ads_keyword_list":
                    return post(sid, "/amazonadv/api/v1/advKeywordManager/getKeywordList", adsQuery(args));
                case "product_list": {
                    ObjectNode body = mapper.createObjectNode();
                    put(body, "groupid", args.get("groupid"));
                    put(body, "marketplaceid", args.get("marketplaceid"));
                    put(body, "search", args.get("search"));
                    body.put("current", clampInt(args.get("current"), 1, 1, 10000));
                    body.put("size", clampInt(args.get("size"), MAX_ROWS, 1, MAX_ROWS));
                    return post(sid, "/amazon/api/v1/report/product/productInfo/productList", body);
                }
                case "product_pageviews": {
                    ObjectNode body = mapper.createObjectNode();
                    put(body, "groupid", args.get("groupid"));
                    put(body, "marketplaceid", args.get("marketplaceid"));
                    put(body, "search", args.get("search"));
                    put(body, "startDate", args.get("startDate"));
                    put(body, "endDate", args.get("endDate"));
                    body.put("current", clampInt(args.get("current"), 1, 1, 10000));
                    body.put("size", clampInt(args.get("size"), MAX_ROWS, 1, MAX_ROWS));
                    return post(sid, "/amazon/api/v1/report/product/amzProductPageviews/getPageViewsList", body);
                }
                case "product_inventory":
                    return get(sid, "/amazon/api/v0/inventry/getInventorySupply",
                        "groupid=" + enc(args.get("groupid")) + "&marketplaceid=" + enc(args.get("marketplaceid"))
                            + "&skuStr=" + enc(args.get("skuStr")));
                default:
                    throw new ToolNotDispatchedException("RUNTIME_TOOL_UNAVAILABLE_OR_FORBIDDEN");
            }
        } catch (ToolNotDispatchedException e) {
            throw e;
        } catch (Exception e) {
            throw new ToolNotDispatchedException("ERP_READ_FAILED");
        }
    }

    private ObjectNode adsQuery(Map<String, Object> args) {
        ObjectNode body = mapper.createObjectNode();
        put(body, "groupid", args.get("groupid"));
        put(body, "profileid", args.get("profileid"));
        put(body, "campaignType", args.getOrDefault("campaignType", "sp"));
        put(body, "fromDate", args.get("fromDate"));
        put(body, "endDate", args.get("endDate"));
        put(body, "name", args.get("name"));
        body.put("current", clampInt(args.get("current"), 1, 1, 10000));
        body.put("size", clampInt(args.get("size"), MAX_ROWS, 1, MAX_ROWS));
        return body;
    }

    /** 只取 Result.data；code 非成功时返回结构化错误，不抛凭证。 */
    private Map<String, Object> post(String sid, String path, ObjectNode body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(gateway + path))
            .timeout(Duration.ofSeconds(60))
            .header("Content-Type", "application/json")
            .header("jsessionid", sid).header("token", sid)
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build();
        return unwrap(http.send(req, HttpResponse.BodyHandlers.ofString()).body());
    }

    private Map<String, Object> get(String sid, String path, String query) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(gateway + path + "?" + query))
            .timeout(Duration.ofSeconds(60))
            .header("jsessionid", sid).header("token", sid)
            .GET().build();
        return unwrap(http.send(req, HttpResponse.BodyHandlers.ofString()).body());
    }

    private Map<String, Object> unwrap(String raw) throws Exception {
        JsonNode root = mapper.readTree(raw == null || raw.isEmpty() ? "{}" : raw);
        Map<String, Object> out = new LinkedHashMap<>();
        // 裸数组返回（如 getProfileIdByGroup 直接返回 List）：无 Result 包装
        if (root.isArray()) {
            out.put("ok", true);
            out.put("data", mapper.convertValue(root, Object.class));
            return out;
        }
        int code = root.path("code").asInt(-1);
        // 无 code 但非数组（部分端点直接返回对象）：视为成功
        if (!root.has("code") && !root.has("msg")) {
            out.put("ok", true);
            out.put("data", mapper.convertValue(root, Object.class));
            return out;
        }
        if (code != 200 && code != 0) {
            out.put("ok", false);
            out.put("error", "ERP_API_" + code);
            out.put("message", root.path("msg").asText(""));
            return out;
        }
        out.put("ok", true);
        JsonNode data = root.get("data");
        out.put("data", data == null ? null : mapper.convertValue(data, Object.class));
        return out;
    }

    private String ensureToken() throws Exception {
        long now = System.currentTimeMillis();
        String cached = token.get();
        if (cached != null && !cached.isEmpty() && now < tokenExpireAt) return cached;
        synchronized (this) {
            if (token.get() != null && !token.get().isEmpty() && System.currentTimeMillis() < tokenExpireAt) return token.get();
            ObjectNode body = mapper.createObjectNode();
            body.put("account", account);
            body.put("password", password);
            HttpRequest req = HttpRequest.newBuilder(URI.create(gateway + "/admin/api/v1/auth/login"))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            JsonNode root = mapper.readTree(resp.body() == null ? "{}" : resp.body());
            JsonNode data = root.get("data");
            String sid = data == null ? null : data.path("session").asText(null);
            if (sid == null || sid.isEmpty()) throw new IllegalStateException("ERP_LOGIN_FAILED");
            token.set(sid);
            tokenExpireAt = System.currentTimeMillis() + TOKEN_TTL_MS;
            return sid;
        }
    }

    private static void put(ObjectNode node, String key, Object value) {
        if (value == null) return;
        String s = String.valueOf(value);
        if (!s.isEmpty()) node.put(key, s);
    }

    private static int clampInt(Object value, int def, int min, int max) {
        if (value == null) return def;
        try {
            int n = Integer.parseInt(String.valueOf(value));
            return Math.max(min, Math.min(max, n));
        } catch (NumberFormatException e) { return def; }
    }

    private static String enc(Object value) {
        try { return java.net.URLEncoder.encode(value == null ? "" : String.valueOf(value), "UTF-8"); }
        catch (Exception e) { return ""; }
    }
}
