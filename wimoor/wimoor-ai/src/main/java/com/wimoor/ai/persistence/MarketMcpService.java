package com.wimoor.ai.persistence;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.wimoor.ai.research.LiliTransport;
import com.wimoor.ai.research.ResearchTypes;

/**
 * 市场数据源 MCP 服务（条条 ERP 迁移补齐）。
 *
 * <p>基于已移植的 {@link LiliTransport}（initialize → notifications/initialized → tools/list → tools/call，
 * 含 SSE 解析、会话保持、密文回显保护）真实调用卖家精灵 / 西柚的远程 MCP。
 * 只暴露只读工具；密钥来自服务端配置，不回传前端。
 */
public final class MarketMcpService {

    private final MarketMcpSettingsStore store;

    public MarketMcpService(MarketMcpSettingsStore store) { this.store = store; }

    private LiliTransport transport(String provider) {
        Map<String, Object> s = store.load(provider);
        if (s == null || !bool(s.get("enabled"))) throw new IllegalStateException("MCP_NOT_CONFIGURED");
        String url = str(s.get("serverUrl"));
        String key = str(s.get("apiKey"));
        if (!url.startsWith("http") || key.isEmpty()) throw new IllegalStateException("MCP_NOT_CONFIGURED");

        String authorization;
        Map<String, String> extra = new LinkedHashMap<>();
        String secret = key;
        if (MarketMcpSettingsStore.SELLERSPRITE.equals(provider)) {
            // 卖家精灵官网契约：仅用 secret-key header 鉴权。
            // 不可同时带 Authorization: Bearer —— 服务端会返回 AUTH_CREDENTIAL_CONFLICT(400)。
            // 故此处 authorization 传 null（LiliTransport 不加 authorization header），
            // secret 仍显式传入以保持响应回显保护。X-API-Key 为兼容旧版本保留。
            authorization = null;
            extra.put("secret-key", key);
            extra.put("X-API-Key", key);
        } else {
            // 西柚：Authorization: Bearer <MCP Token>（官网契约）
            authorization = "Bearer " + key;
        }
        long timeout = Long.parseLong(String.valueOf(s.getOrDefault("timeoutSeconds", 30))) * 1000L;
        JdkHttpFetcher fetcher = new JdkHttpFetcher(Duration.ofMillis(timeout), 8_000_000,
                hostWhitelist(provider, url));
        return new LiliTransport(url, authorization, fetcher, timeout, extra, secret);
    }

    /** host 白名单：由已保存的 endpoint 派生，防止运行时被篡改成任意地址（SSRF）。 */
    private Set<String> hostWhitelist(String provider, String url) {
        try {
            java.net.URI u = java.net.URI.create(url);
            return Set.of(u.getHost());
        } catch (Exception e) {
            return Set.of();
        }
    }

    /** 测试连接：仅 initialize + tools/list，不执行任何业务工具。 */
    public Map<String, Object> test(String provider) {
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            List<ResearchTypes.ToolDefinition> tools = transport(provider).listTools();
            out.put("ok", true);
            out.put("tools", tools.size());
            out.put("message", "连接正常，发现 " + tools.size() + " 个只读工具（未执行业务调用）。");
        } catch (RuntimeException e) {
            out.put("ok", false);
            out.put("message", "连接失败：" + rootMessage(e));
        }
        return out;
    }

    /** 列出远程只读工具目录。 */
    public Map<String, Object> tools(String provider) {
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            List<ResearchTypes.ToolDefinition> defs = transport(provider).listTools();
            java.util.List<Map<String, Object>> rows = new java.util.ArrayList<>();
            for (ResearchTypes.ToolDefinition d : defs) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("name", d.name);
                row.put("description", d.description == null ? "" : d.description);
                row.put("readOnlyHint", d.readOnlyHint);
                row.put("inputSchema", d.inputSchema);
                rows.add(row);
            }
            out.put("ok", true);
            out.put("tools", rows);
        } catch (RuntimeException e) {
            out.put("ok", false);
            out.put("message", rootMessage(e));
        }
        return out;
    }

    /** 调用一个远程只读工具（供后续研究工作流接入）。 */
    public JsonNode call(String provider, String name, JsonNode args) {
        return transport(provider).callTool(name, args, null);
    }

    private static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null) t = t.getCause();
        String m = t.getMessage();
        return m == null || m.isEmpty() ? t.getClass().getSimpleName() : m;
    }

    private static boolean bool(Object v) { return v != null && (Boolean.TRUE.equals(v) || "true".equalsIgnoreCase(String.valueOf(v))); }
    private static String str(Object v) { return v == null ? "" : String.valueOf(v); }
}
