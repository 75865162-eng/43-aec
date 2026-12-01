package com.wimoor.ai.persistence;

import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;

import com.wimoor.ai.skill.AiModelSettings;

/**
 * AI 模型配置的 JDBC 存储（条条 ERP 迁移补齐）。
 *
 * <p>全局单条配置（scope='default'）。apiKey 以明文存 db_ai（与 ERP 其他凭证一致的内部库），
 * 读取时对返回前端的视图脱敏；服务端调用大模型时用完整值。表由 mysql-init 幂等迁移创建。
 */
public final class JdbcModelSettingsStore {

    private static final String SCOPE = "default";
    private final JdbcTemplate jdbc;

    public JdbcModelSettingsStore(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public AiModelSettings load() {
        try {
            return jdbc.query("SELECT api_key,model,provider,wire_api,endpoint,updated_at FROM ai_model_settings WHERE scope=?",
                rs -> {
                    if (!rs.next()) return null;
                    AiModelSettings s = new AiModelSettings();
                    s.setApiKey(rs.getString("api_key"));
                    s.setModel(nullToEmpty(rs.getString("model")));
                    s.setProvider(nullToEmpty(rs.getString("provider")));
                    s.setWireApi(nullToEmpty(rs.getString("wire_api")));
                    s.setEndpoint(nullToEmpty(rs.getString("endpoint")));
                    return s;
                }, SCOPE);
        } catch (Exception e) {
            return null;
        }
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
        m.put("source", "db_ai");
        return m;
    }

    private static String nullToEmpty(String s) { return s == null ? "" : s; }
}
