package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-11T01:46:00.411Z；修改原因/内容：实现 Dify 专家端口：订阅专家流式增量，聚合正文/思考与 _usage_final 统计；代码来源：AI生成

import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import vip.mate.agent.AgentService;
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
    public AgentReply chat(long agentId, String prompt, String conversationId, Long workspaceId) {
        ChatOrigin origin = ChatOrigin.EMPTY
                .withAgent(agentId)
                .withConversationId(conversationId)
                .withWorkspace(workspaceId, null);
        Flux<AgentService.StreamDelta> stream = agentService.chatStructuredStream(
                agentId, prompt, conversationId, "", null, origin);

        StringBuilder text = new StringBuilder();
        StringBuilder thinking = new StringBuilder();
        Map<String, Object> usage = new LinkedHashMap<>();
        stream.doOnNext(delta -> {
            if (delta.isEvent()) {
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
