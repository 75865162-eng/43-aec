package com.wimoor.ai.persistence;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 市场数据源 MCP 配置存储（条条 ERP 迁移补齐）。
 *
 * <p>保存卖家精灵 / 西柚的 MCP 连接配置（端点、密钥、站点、超时、协议）。
 * 全局单条按 provider 区分（scope='sellersprite' / 'xiyou'）。密钥为服务端持有，
 * 读取时对返回前端的视图脱敏；服务端调用真实 MCP 时使用完整值。表由 mysql-init 幂等迁移创建。
 */
public final class MarketMcpSettingsStore {

    public static final String SELLERSPRITE = "sellersprite";
    public static final String XIYOU = "xiyou";

    private final JdbcTemplate jdbc;

    public MarketMcpSettingsStore(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** 完整配置（服务端内部使用）。 */
    public Map<String, Object> load(String provider) {
        try {
            return jdbc.query("SELECT provider,enabled,server_url,api_key,marketplace,timeout_seconds,protocol_version,updated_at "
                    + "FROM ai_market_mcp_settings WHERE provider=?", rs -> {
                if (!rs.next()) return null;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("provider", rs.getString("provider"));
                m.put("enabled", rs.getBoolean("enabled"));
                m.put("serverUrl", rs.getString("server_url"));
                m.put("apiKey", str(rs.getString("api_key")));
                m.put("marketplace", rs.getString("marketplace"));
                m.put("timeoutSeconds", rs.getInt("timeout_seconds"));
                m.put("protocolVersion", rs.getString("protocol_version"));
                return m;
            }, provider);
        } catch (Exception e) {
            return null;
        }
    }

    /** 全字段保存（upsert）。apiKey 为空字符串表示清空。 */
    public void save(String provider, Map<String, Object> s) {
        long now = System.currentTimeMillis();
        jdbc.update("INSERT INTO ai_market_mcp_settings(provider,enabled,server_url,api_key,marketplace,timeout_seconds,protocol_version,updated_at) "
                + "VALUES(?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE enabled=VALUES(enabled),server_url=VALUES(server_url),"
                + "api_key=VALUES(api_key),marketplace=VALUES(marketplace),timeout_seconds=VALUES(timeout_seconds),"
                + "protocol_version=VALUES(protocol_version),updated_at=VALUES(updated_at)",
                provider, bool(s.get("enabled")), str(s.get("serverUrl")), str(s.get("apiKey")),
                str(s.get("marketplace")), integer(s.get("timeoutSeconds"), 30), str(s.get("protocolVersion")), now);
    }

    /** 列出全部已保存配置（仅 provider 列表，供管理页动态渲染）。 */
    public java.util.List<Map<String, Object>> list() {
        try {
            return jdbc.query("SELECT provider,enabled,server_url,marketplace,timeout_seconds,protocol_version,updated_at "
                    + "FROM ai_market_mcp_settings ORDER BY provider", (rs, rowNum) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("provider", rs.getString("provider"));
                m.put("enabled", rs.getBoolean("enabled"));
                m.put("serverUrl", rs.getString("server_url"));
                m.put("marketplace", rs.getString("marketplace"));
                m.put("timeoutSeconds", rs.getInt("timeout_seconds"));
                m.put("protocolVersion", rs.getString("protocol_version"));
                m.put("updatedAt", rs.getLong("updated_at"));
                return m;
            });
        } catch (Exception e) {
            return java.util.Collections.emptyList();
        }
    }

    /** 删除一条配置（幂等）。 */
    public void delete(String provider) {
        jdbc.update("DELETE FROM ai_market_mcp_settings WHERE provider=?", provider);
    }

    /** 脱敏视图：apiKey 只标记是否已配置，绝不回传明文。 */
    public Map<String, Object> view(String provider) {
        Map<String, Object> s = load(provider);
        Map<String, Object> m = new LinkedHashMap<>();
        if (s == null) {
            m.put("provider", provider);
            m.put("enabled", false);
            m.put("serverUrl", defaultUrl(provider));
            m.put("hasApiKey", false);
            m.put("marketplace", "US");
            m.put("timeoutSeconds", 30);
            m.put("protocolVersion", "streamableHttp");
            m.put("configured", false);
            m.put("source", "db_ai");
            return m;
        }
        String url = str(s.get("serverUrl"));
        boolean hasKey = !str(s.get("apiKey")).isEmpty();
        m.put("provider", provider);
        m.put("enabled", bool(s.get("enabled")));
        m.put("serverUrl", url);
        m.put("hasApiKey", hasKey);
        m.put("marketplace", str(s.get("marketplace")));
        m.put("timeoutSeconds", integer(s.get("timeoutSeconds"), 30));
        m.put("protocolVersion", str(s.get("protocolVersion")));
        m.put("configured", bool(s.get("enabled")) && url.startsWith("http") && hasKey);
        m.put("source", "db_ai");
        return m;
    }

    public static String defaultUrl(String provider) {
        return SELLERSPRITE.equals(provider)
                ? "https://mcp.sellersprite.com/v2/mcp"
                : XIYOU.equals(provider) ? "https://mcp.xydc.com/mcp" : "";
    }

    private static String str(Object v) { return v == null ? "" : String.valueOf(v); }
    private static boolean bool(Object v) { return v != null && (Boolean.TRUE.equals(v) || "true".equalsIgnoreCase(String.valueOf(v)) || "1".equals(String.valueOf(v))); }
    private static int integer(Object v, int def) {
        if (v == null) return def;
        try { return Integer.parseInt(String.valueOf(v)); } catch (NumberFormatException e) { return def; }
    }
}
