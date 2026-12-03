package com.aec.ai.chat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.aec.ai.chat.ChatTypes.ToolDescriptor;
import com.aec.ai.lili.Ports.McpTransport;
import com.aec.ai.lili.Ports.ToolNotDispatchedException;

/** ERP chat 适配器确定性测试：工具前缀、只读标记、groupid 服务端注入。 */
class ErpChatToolTransportTest {

    private static Map<String, Object> tool(String name, boolean readOnly) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("description", "desc-" + name);
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("required", java.util.Arrays.asList("groupid", "fromdatestr"));
        m.put("inputSchema", schema);
        Map<String, Object> ann = new LinkedHashMap<>();
        ann.put("readOnlyHint", readOnly);
        m.put("annotations", ann);
        return m;
    }

    /** 记录最后一次 callTool 收到的 args，验证 groupid 覆盖。 */
    private static final class RecordingTransport implements McpTransport {
        Map<String, Object> lastArgs;
        String lastName;
        final List<Map<String, Object>> tools = new ArrayList<>();
        RecordingTransport() {
            tools.add(tool("sales_summary", true));
            tools.add(tool("dangerous_write", false));
        }
        @Override public List<Map<String, Object>> listTools() { return tools; }
        @Override public Object callTool(String name, Map<String, Object> args, Map<String, Object> schema) {
            this.lastName = name; this.lastArgs = args; return Map.of("ok", true);
        }
    }

    @Test
    void prefixesNamesAndFiltersReadOnlyHint() {
        RecordingTransport delegate = new RecordingTransport();
        ErpChatToolTransport adapter = new ErpChatToolTransport(delegate, "102184196314759643");
        assertEquals("erp", adapter.id());
        List<ToolDescriptor> tools = adapter.listTools();
        assertEquals(2, tools.size());
        ToolDescriptor first = tools.get(0);
        assertEquals("erp__sales_summary", first.getName());
        // 描述须告知 groupid 由系统注入，避免模型因“需要 groupid”拒绝调用。
        assertTrue(first.getDescription().contains("groupid 已由系统自动注入"));
        assertEquals("available", first.getAvailability());
        assertEquals("read", first.getPermission());
        assertTrue(first.getReadOnlyHint());
        // groupid 从必填项移除，模型只需填业务参数。
        java.util.List<?> required = (java.util.List<?>) first.getInputSchema().get("required");
        assertFalse(required.contains("groupid"));
        assertTrue(required.contains("fromdatestr"));
        // 非只读工具保留标记（由 Runtime 层按策略决定是否 blocked，适配器如实反映）。
        ToolDescriptor write = tools.get(1);
        assertFalse(write.getReadOnlyHint());
        assertFalse(adapter.isReadOnly(write));
    }

    @Test
    void callStripsPrefixAndInjectsServerGroupId() {
        RecordingTransport delegate = new RecordingTransport();
        ErpChatToolTransport adapter = new ErpChatToolTransport(delegate, "102184196314759643");
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("groupid", "模型编造的组织");
        args.put("fromdatestr", "2026-11-01");
        adapter.callTool("erp__sales_summary", args);
        assertEquals("sales_summary", delegate.lastName);
        // 模型传入的 groupid 被服务端值覆盖，避免越权/编造。
        assertEquals("102184196314759643", delegate.lastArgs.get("groupid"));
        assertNotNull(delegate.lastArgs.get("fromdatestr"));
    }
}
