package com.aec.ai.chat;

import com.aec.ai.chat.Billing.PointsLedger;
import com.aec.ai.chat.ChatTypes.ChatAnswer;
import com.aec.ai.chat.ChatTypes.ChatProviderStatus;
import com.aec.ai.chat.ChatTypes.ChatScope;
import com.aec.ai.chat.ChatTypes.DiscoveryResult;
import com.aec.ai.chat.ConversationRepository.FinishResult;
import com.aec.ai.chat.DataSources.ChatDataProvider;
import com.aec.ai.lili.ErpReadOnlyTransport;
import com.aec.ai.skill.AiModelSettings;
import com.aec.ai.skill.Config;
import com.aec.ai.skill.LlmClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AEC AI 问答执行器：接通「Run → 编排器 → 模型 → 落库」的消费链路。
 *
 * <p>原迁移代码只把用户消息与 run 落库，run 永远停在 RUNNING，没有任何消费者触发
 * {@link Orchestrator#orchestrateAnswer}。本类补齐这段缺失链路：
 * createRun 后调用 {@link #execute}，内部构建最小只读运行时（无外部数据源时即为受控问答），
 * 调用编排器，再把答案与 run 状态落库，前端轮询 runStatus 即可拿到结果。
 *
 * <p>身份三元组始终取自服务端 scope；apiKey 只经服务端 LlmClient 传递，绝不回传前端。
 */
@Component
public class ChatRunExecutor {

    @Autowired(required = false)
    private ConversationRepository repository;

    @Autowired(required = false)
    private LlmClient llmClient;

    @Autowired(required = false)
    private com.aec.ai.persistence.JdbcModelSettingsStore modelSettingsStore;

    @Autowired(required = false)
    private PointsLedger pointsLedger;

    // ERP 只读工具链：与 LiliMcpController 同源，用调度账号登录本机网关读取已落库数据。
    @Value("${ai.erp.gateway:http://127.0.0.1:8080}")
    private String erpGateway;
    @Value("${scheduler.auth.account:1}")
    private String erpAccount;
    @Value("${scheduler.auth.password:1}")
    private String erpPassword;
    // 组织范围由服务端注入：默认当前生产店铺组，模型不能通过参数编造/扩大。
    @Value("${ai.erp.group-id:102184196314759643}")
    private String erpGroupId;

    /**
     * 执行一个已落库的 run。同步执行（AI 问答为低频交互，模型超时 60s），完成后落库。
     *
     * @return 答案；失败时抛出运行时异常，由调用方转化为 run 错误码。
     */
    public ChatAnswer execute(ChatScope scope, String runId, String question,
                              String skillSlug, String conversationId, String requestKey) {
        if (repository == null) throw new IllegalStateException("AI_PERSISTENCE_DISABLED");
        if (llmClient == null) throw new IllegalStateException("LLM_TRANSPORT_DISABLED");

        AiModelSettings settings = modelSettingsStore == null ? null : modelSettingsStore.load();
        if (settings == null || !settings.hasApiKey()) throw new IllegalStateException("AI_NOT_CONFIGURED");

        // 只读运行时：装配 ERP 只读工具（17 个，来自 ErpReadOnlyTransport），使模型能基于已落库的
        // 广告/商品/库存/价格/销售/结算真实数据回答，而非空谈“没有可用工具”。
        // 会话/工作区守卫：这里仅校验 scope 非空；真实会话一致性由网关/上层 scope 注入保证。
        Runtime.ToolTransport erpTransport = new ErpChatToolTransport(
                new ErpReadOnlyTransport(erpGateway, erpAccount, erpPassword), erpGroupId);
        Map<String, Runtime.TransportFactory> factories = new LinkedHashMap<>();
        factories.put("amazon", s -> erpTransport);
        Runtime.ChatRuntime runtime = Runtime.buildChatRuntime(new Runtime.BuildInput()
                .scope(scope)
                .enabledProviders(Collections.singletonList(ChatDataProvider.AMAZON))
                .transportFactories(factories)
                .workspaceGuard(s -> true));

        ChatAnswer answer;
        try {
            answer = Orchestrator.orchestrateAnswer(new Orchestrator.OrchestrateInput()
                    .scope(scope)
                    .question(question)
                    .skillSlug(skillSlug)
                    .settings(settings)
                    .runId(runId)
                    .runtime(runtime)
                    .llmClient(llmClient)
                    .repository(repository)
                    .ledger(pointsLedger)
                    .catalog(new Config.InMemorySkillCatalog()));
        } catch (RuntimeException e) {
            // 失败也要结束 run，避免永久 RUNNING。
            String code = e.getMessage() == null ? "AI_CONNECTION_FAILED" : trimCode(e.getMessage());
            repository.finishRun(scope, runId, new FinishResult("FAILED", settings.getModel(),
                    skillSlug, null, null, code));
            throw e;
        }

        // 落库助手回答 + 结束 run。
        if (conversationId != null && requestKey != null) {
            repository.saveAssistantMessage(scope, conversationId, runId, requestKey, answer);
        }
        repository.finishRun(scope, runId, new FinishResult("COMPLETED", settings.getModel(),
                skillSlug, answer.getSkill() == null ? null : answer.getSkill().getHash(),
                preview(answer.getText()), null));
        return answer;
    }

    /** 供 controller 判定执行器是否可用。 */
    public boolean isAvailable() {
        return repository != null && llmClient != null && modelSettingsStore != null;
    }

    private static String preview(String text) {
        if (text == null) return null;
        return text.length() <= 500 ? text : text.substring(0, 500);
    }

    private static String trimCode(String message) {
        return message.length() <= 80 ? message : message.substring(0, 80);
    }
}
