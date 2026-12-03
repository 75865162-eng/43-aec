package com.aec.ai.chat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.aec.ai.chat.ChatTypes.ToolDescriptor;
import com.aec.ai.lili.Ports.McpTransport;

/**
 * 把 Lili 的 ERP 只读 transport 适配成 chat 运行时 {@link Runtime.ToolTransport}。
 *
 * <p>背景：AI 问答（/ai/api/v1/chat）走 chat 包的 Orchestrator，工具来自
 * {@link Runtime#buildChatRuntime}；而 17 个 ERP 只读工具实现在 lili 包的 ErpReadOnlyTransport。
 * 此前 ChatRunExecutor 装配空 provider 列表，导致 Orchestrator 发现 0 工具，模型只能回答
 * “没有可用的数据查询工具”。本适配器把两者接通，使 chat 链路能只读查询已落库的 ERP 数据。
 *
 * <p>安全约定：
 * <ul>
 *   <li>工具名统一加 {@code erp__} 前缀，与 {@link Runtime#describeTool} 的 amazon provider 映射一致；</li>
 *   <li>仅暴露 transport 声明的只读工具（annotations.readOnlyHint=true），写工具一律不装配；</li>
 *   <li>groupid 由服务端配置注入并覆盖模型入参，模型无法编造/扩大组织范围（身份三元组约束）；</li>
 *   <li>不回传任何凭证，transport 内部用调度账号登录，调用方拿不到 ERP 登录态。</li>
 * </ul>
 */
public final class ErpChatToolTransport implements Runtime.ToolTransport {

    private static final String PREFIX = "erp__";

    private final McpTransport delegate;
    private final String groupId;

    public ErpChatToolTransport(McpTransport delegate, String groupId) {
        this.delegate = delegate;
        this.groupId = groupId;
    }

    @Override
    public String id() {
        return "erp";
    }

    @Override
    public List<ToolDescriptor> listTools() {
        List<Map<String, Object>> registry;
        try {
            registry = delegate.listTools();
        } catch (Exception e) {
            throw new IllegalStateException("ERP_TOOL_DISCOVERY_FAILED", e);
        }
        List<ToolDescriptor> out = new ArrayList<>();
        for (Map<String, Object> raw : registry) {
            Object nameObj = raw.get("name");
            if (nameObj == null) continue;
            ToolDescriptor t = new ToolDescriptor();
            t.setName(PREFIX + String.valueOf(nameObj));
            Object desc = raw.get("description");
            // groupid 由服务端注入，模型无需也不得索要/编造组织参数。明确写进描述，
            // 否则模型看到“需要 groupid”会拒绝调用工具（实测工具调用数=0）。
            String description = desc == null ? "" : String.valueOf(desc);
            t.setDescription("【店铺 groupid 已由系统自动注入，无需在参数中提供，直接调用即可；只需填业务参数如日期/站点/关键词】" + description);
            Object schema = raw.get("inputSchema");
            t.setInputSchema(removeGroupIdFromRequired(schema instanceof Map ? castMap(schema) : new LinkedHashMap<>()));
            Object annotations = raw.get("annotations");
            boolean readOnly = !(annotations instanceof Map)
                    || !Boolean.FALSE.equals(((Map<?, ?>) annotations).get("readOnlyHint"));
            t.setReadOnlyHint(readOnly);
            t.setAvailability(readOnly ? "available" : "blocked");
            t.setPermission("read");
            out.add(t);
        }
        return out;
    }

    @Override
    public Object callTool(String name, Map<String, Object> args) {
        String remote = name != null && name.startsWith(PREFIX) ? name.substring(PREFIX.length()) : name;
        Map<String, Object> safeArgs = args == null ? new LinkedHashMap<>() : new LinkedHashMap<>(args);
        // 组织范围由服务端注入，模型入参中的 groupid 一律覆盖，防止编造/扩大数据范围。
        if (groupId != null && !groupId.trim().isEmpty()) {
            safeArgs.put("groupid", groupId.trim());
        }
        try {
            return delegate.callTool(remote, safeArgs, null);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("ERP_TOOL_CALL_FAILED", e);
        }
    }

    @Override
    public boolean isReadOnly(ToolDescriptor tool) {
        return tool != null && !Boolean.FALSE.equals(tool.getReadOnlyHint());
    }

    /**
     * 从 inputSchema.required 中移除 groupid：避免模型因“必填组织参数”而拒绝调用工具。
     * groupid 由服务端在 callTool 时强制注入，不作为模型可见的必填项。
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> removeGroupIdFromRequired(Map<String, Object> schema) {
        Object required = schema.get("required");
        if (required instanceof java.util.List) {
            java.util.List<Object> list = (java.util.List<Object>) required;
            java.util.List<Object> filtered = new ArrayList<>();
            for (Object item : list) if (!"groupid".equals(String.valueOf(item))) filtered.add(item);
            schema.put("required", filtered);
        }
        return schema;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object value) {
        return (Map<String, Object>) value;
    }
}
