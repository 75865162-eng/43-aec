package com.wimoor.ai.persistence;

import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;

import com.wimoor.ai.skill.AiModelSettings;

/**
 * AI 模型配置的 JDBC 存储（AEC 迁移补齐）。
 *
 * <p>全局单条配置（scope='default'）。apiKey 以明文存 db_ai（与 ERP 其他凭证一致的内部库），
 * 读取时对返回前端的视图脱敏；服务端调用大模型时用完整值。表由 mysql-init 幂等迁移创建。
 */
public final class JdbcModelSettingsStore {

    private static final String SCOPE = "default";
    private final JdbcTemplate jdbc;
    /** 环境变量回退：部署脚本注入的 ai.llm.* 在 DB 未配置时生效。 */
    private final org.springframework.core.env.Environment env;

    public JdbcModelSettingsStore(JdbcTemplate jdbc) { this(jdbc, null); }

    public JdbcModelSettingsStore(JdbcTemplate jdbc, org.springframework.core.env.Environment env) {
        this.jdbc = jdbc;
        this.env = env;
    }

    public AiModelSettings load() {
        AiModelSettings s = null;
        try {
            s = jdbc.query("SELECT api_key,model,provider,wire_api,endpoint,updated_at FROM ai_model_settings WHERE scope=?",
                rs -> {
                    if (!rs.next()) return null;
                    AiModelSettings x = new AiModelSettings();
                    x.setApiKey(rs.getString("api_key"));
                    x.setModel(nullToEmpty(rs.getString("model")));
                    x.setProvider(nullToEmpty(rs.getString("provider")));
                    x.setWireApi(nullToEmpty(rs.getString("wire_api")));
                    x.setEndpoint(nullToEmpty(rs.getString("endpoint")));
                    return x;
                }, SCOPE);
        } catch (Exception e) {
            s = null;
        }
        // DB 无有效配置时回退到环境变量（部署脚本 --ai.llm.* 注入）。
        if (s == null || !s.hasApiKey()) {
            AiModelSettings fromEnv = fromEnvironment();
            if (fromEnv != null && fromEnv.hasApiKey()) return fromEnv;
        }
        return s;
    }

    /** 由环境变量构造配置：apiKey / endpoint(baseUrl) / model / wireApi / provider。 */
    private AiModelSettings fromEnvironment() {
        if (env == null) return null;
        String key = env.getProperty("ai.llm.apiKey", "");
        if (key == null || key.isEmpty() || key.startsWith("your_")) return null;
        String baseUrl = env.getProperty("ai.llm.baseUrl", "");
        String model = env.getProperty("ai.llm.model", "");
        String wireApi = env.getProperty("ai.llm.wireApi", "chat_completions");
        String provider = env.getProperty("ai.llm.provider", "openai");
        // baseUrl 允许直接填完整 endpoint，也允许填 base（自动补 /v1/responses 或 /v1/chat/completions）。
        String endpoint = normalizeEndpoint(baseUrl, wireApi);
        return new AiModelSettings(key, model, provider, wireApi, endpoint);
    }

    private static String normalizeEndpoint(String baseUrl, String wireApi) {
        if (baseUrl == null || baseUrl.isEmpty()) return "";
        String b = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        if (b.contains("/chat/completions") || b.contains("/responses")) return b;
        return b + ("chat_completions".equals(wireApi) ? "/v1/chat/completions" : "/v1/responses");
    }

    /** 全字段保存（upsert）。apiKey 为空字符串表示清空。 */
    public void save(AiModelSettings s) {
        long now = System.currentTimeMillis();
        jdbc.update("INSERT INTO ai_model_settings(scope,api_key,model,provider,wire_api,endpoint,updated_at) "
            + "VALUES(?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE api_key=VALUES(api_key),model=VALUES(model),"
            + "provider=VALUES(provider),wire_api=VALUES(wire_api),endpoint=VALUES(endpoint),updated_at=VALUES(updated_at)",
            SCOPE, nullToEmpty(s.getApiKey()), nullToEmpty(s.getModel()), nullToEmpty(s.getProvider()),
            nullToEmpty(s.getWireApi()), nullToEmpty(s.getEndpoint()), now);
    }

    /** 返回前端的脱敏视图：apiKey 只标记是否已配置，绝不回传明文。 */
    public Map<String, Object> view() {
        AiModelSettings s = load();
        boolean configured = s != null && s.hasApiKey() && s.getEndpoint() != null && !s.getEndpoint().isEmpty();
        java.util.LinkedHashMap<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("configured", configured);
        m.put("apiKeyConfigured", s != null && s.hasApiKey());
        m.put("model", s == null ? "" : s.getModel());
        m.put("provider", s == null ? "" : s.getProvider());
        m.put("wireApi", s == null ? "chat_completions" : s.getWireApi());
        m.put("endpoint", s == null ? "" : s.getEndpoint());
        // 标明配置来源：DB 还是环境变量，避免前端误判密钥来源。
        AiModelSettings db = null;
        try {
            db = jdbc.query("SELECT api_key FROM ai_model_settings WHERE scope=?", rs -> {
                if (!rs.next()) return null;
                AiModelSettings x = new AiModelSettings();
                x.setApiKey(rs.getString("api_key"));
                return x;
            }, SCOPE);
        } catch (Exception ignored) {}
        m.put("source", (db != null && db.hasApiKey()) ? "db_ai" : "env");
        return m;
    }

    private static String nullToEmpty(String s) { return s == null ? "" : s; }
}
