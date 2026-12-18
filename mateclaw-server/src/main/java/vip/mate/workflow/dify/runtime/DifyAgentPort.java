package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-11T01:46:00.411Z；修改原因/内容：新增 Dify 专家节点调用端口，隔离 AgentService 并有界返回流式聚合结果；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：新增流式调用、增量事件与发起人上下文，同步 chat 保留为兼容包装；代码来源：AI生成

import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
// 修改人:祝奔；时间：2026-12-14T14:11:35.718Z；修改原因/内容：调用方可传入逐字增量接收器，修复专家节点只返回整段结果的问题；代码来源：AI生成
import java.util.function.BiConsumer;

/**
 * Dify 专家节点调用端口。生产实现从专家流式响应聚合终值；单测可直接打桩。
 */
public interface DifyAgentPort {

    /** 聚合后的专家回复：正文、思考过程与可选的 token/模型统计。 */
    record AgentReply(String text, String thinking, Map<String, Object> usage) {
    }

    /** 专家流式增量：正文、思考或具名事件（工具/审批/usage）。 */
    record AgentDelta(String content, String thinking, String eventType,
                      Map<String, Object> eventData, boolean event) {

        public static AgentDelta content(String content) {
            return new AgentDelta(content, null, null, null, false);
        }

        public static AgentDelta thinking(String thinking) {
            return new AgentDelta(null, thinking, null, null, false);
        }

        public static AgentDelta event(String eventType, Map<String, Object> eventData) {
            return new AgentDelta(null, null, eventType, eventData, true);
        }
    }

    /** 发起人上下文，用于对齐 /chat/stream 的 ChatOrigin（工作区、用户、baseUrl）。 */
    record AgentCallContext(Long workspaceId, String username, Long requesterUserId, String baseUrl,
                            BiConsumer<String, String> deltaSink) {

        public AgentCallContext(Long workspaceId, String username, Long requesterUserId, String baseUrl) {
            this(workspaceId, username, requesterUserId, baseUrl, null);
        }
    }

    /**
     * 调用指定专家。conversationId 由节点为每次执行单独生成，避免复用用户对话历史。
     */
    AgentReply chat(long agentId, String prompt, String conversationId, Long workspaceId);

    /**
     * 流式调用指定专家；默认实现从同步结果构造增量，保持既有打桩兼容。
     */
    default Flux<AgentDelta> chatStream(long agentId, String prompt, String conversationId,
                                        AgentCallContext callContext) {
        AgentReply reply = chat(agentId, prompt, conversationId,
                callContext == null ? null : callContext.workspaceId());
        List<AgentDelta> deltas = new ArrayList<>();
        if (reply.thinking() != null && !reply.thinking().isBlank()) {
            deltas.add(AgentDelta.thinking(reply.thinking()));
        }
        if (reply.text() != null && !reply.text().isEmpty()) {
            deltas.add(AgentDelta.content(reply.text()));
        }
        if (reply.usage() != null && !reply.usage().isEmpty()) {
            deltas.add(AgentDelta.event("_usage_final", reply.usage()));
        }
        return Flux.fromIterable(deltas);
    }
}
