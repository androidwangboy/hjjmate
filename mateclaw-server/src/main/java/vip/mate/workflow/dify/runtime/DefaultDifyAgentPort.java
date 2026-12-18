package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-11T01:46:00.411Z；修改原因/内容：实现 Dify 专家端口：订阅专家流式增量，聚合正文/思考与 _usage_final 统计；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：直接转发 chatStructuredStream 的正文/思考/具名事件，同步 chat 改为聚合包装并补齐 ChatOrigin；代码来源：AI生成

import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import vip.mate.agent.AgentService;
// 修改人:祝奔；时间：2026-12-14T14:11:35.718Z；修改原因/内容：订阅 agent 图内逐字增量并旁路到工作流 SSE；代码来源：AI生成
import vip.mate.agent.context.AgentDeltaSinkRegistry;
import vip.mate.agent.context.ChatOrigin;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 默认专家端口：消费 AgentService 的结构化流并聚合成一次同步回复。
 * 聚合规则与 AgentService.collectChatResult 保持一致，不改动专家对话路径。
 */
@Component
public class DefaultDifyAgentPort implements DifyAgentPort {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(10);

    private final AgentService agentService;

    public DefaultDifyAgentPort(AgentService agentService) {
        this.agentService = agentService;
    }

    @Override
    public Flux<AgentDelta> chatStream(long agentId, String prompt, String conversationId,
                                        AgentCallContext callContext) {
        // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：对齐 ChatController.memoryOrigin，携带用户名、工作区与 baseUrl；代码来源：AI生成
        ChatOrigin origin;
        String username = callContext == null || callContext.username() == null ? "" : callContext.username();
        if (callContext == null) {
            origin = ChatOrigin.EMPTY.withAgent(agentId).withConversationId(conversationId);
        } else {
            origin = ChatOrigin.web(conversationId, username, callContext.workspaceId(), null,
                            callContext.baseUrl(), callContext.requesterUserId())
                    .withAgent(agentId);
        }
        Flux<AgentService.StreamDelta> stream = agentService.chatStructuredStream(
                agentId, prompt, conversationId, username, null, origin);
        // 修改人:祝奔；时间：2026-12-14T14:11:35.718Z；修改原因/内容：chatStructuredStream 按设计不发正文逐字增量；有旁路接收器时订阅图内广播，无接收器时退回同步聚合路径；代码来源：AI生成
        boolean liveSink = callContext != null && callContext.deltaSink() != null;
        if (liveSink) {
            AgentDeltaSinkRegistry.register(conversationId, callContext.deltaSink());
        }

        return stream.map(delta -> {
            if (delta.isEvent()) {
                return AgentDelta.event(delta.eventType(), delta.eventData());
            }
            if (delta.content() != null) {
                return AgentDelta.content(delta.content());
            }
            if (delta.thinking() != null) {
                return AgentDelta.thinking(delta.thinking());
            }
            return null;
        }).filter(delta -> delta != null)
                .doFinally(signal -> {
                    if (liveSink) {
                        AgentDeltaSinkRegistry.unregister(conversationId);
                    }
                });
    }

    @Override
    public AgentReply chat(long agentId, String prompt, String conversationId, Long workspaceId) {
        StringBuilder text = new StringBuilder();
        StringBuilder thinking = new StringBuilder();
        Map<String, Object> usage = new LinkedHashMap<>();
        chatStream(agentId, prompt, conversationId,
                new AgentCallContext(workspaceId, null, null, null))
                .doOnNext(delta -> {
                    if (delta.event()) {
                        if ("_usage_final".equals(delta.eventType()) && delta.eventData() != null) {
                            Map<String, Object> data = delta.eventData();
                            copyUsage(data, "promptTokens", usage);
                            copyUsage(data, "completionTokens", usage);
                            copyUsage(data, "runtimeModelName", usage);
                            copyUsage(data, "runtimeProviderId", usage);
                        }
                        return;
                    }
                    if (delta.content() != null) {
                        text.append(delta.content());
                    }
                    if (delta.thinking() != null) {
                        thinking.append(delta.thinking());
                    }
                }).blockLast(DEFAULT_TIMEOUT);

        return new AgentReply(text.toString(), thinking.toString(), usage);
    }

    private static void copyUsage(Map<String, Object> source, String key, Map<String, Object> target) {
        Object value = source.get(key);
        if (value != null) {
            target.put(key, value);
        }
    }
}
