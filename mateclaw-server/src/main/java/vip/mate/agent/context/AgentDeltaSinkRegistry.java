package vip.mate.agent.context;

// 修改人:祝奔；时间：2026-12-14T14:11:35.718Z；修改原因/内容：新增按 conversationId 索引的正文/思考增量旁路注册表，供 Dify 工作流等非 /chat/stream 调用方逐字接收；代码来源：AI生成

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Agent 逐字增量的旁路接收器注册表。
 *
 * <p>主聊天的 content_delta/thinking_delta 由 NodeStreamingChatHelper 直推 ChatStreamTracker；
 * 其它调用方（如 Dify 工作流专家节点）用自己唯一的 conversationId 注册接收器，即可拿到
 * 同一份逐字增量，而不需要改动主聊天广播路径。按 conversationId 索引而非 ThreadLocal，
 * 因此 LLM 流在其它 Reactor 线程上发射时也能可靠送达。
 */
public final class AgentDeltaSinkRegistry {

    private static final ConcurrentHashMap<String, BiConsumer<String, String>> SINKS =
            new ConcurrentHashMap<>();

    private AgentDeltaSinkRegistry() {
    }

    public static void register(String conversationId, BiConsumer<String, String> sink) {
        if (conversationId != null && !conversationId.isEmpty() && sink != null) {
            SINKS.put(conversationId, sink);
        }
    }

    public static void unregister(String conversationId) {
        if (conversationId != null) {
            SINKS.remove(conversationId);
        }
    }

    /** 由 NodeStreamingChatHelper.broadcastDelta 调用；eventName 为 content_delta / thinking_delta。 */
    public static void emit(String conversationId, String eventName, String delta) {
        if (conversationId == null || delta == null || delta.isEmpty()) {
            return;
        }
        BiConsumer<String, String> sink = SINKS.get(conversationId);
        if (sink == null) {
            return;
        }
        try {
            sink.accept(eventName, delta);
        } catch (Exception ignored) {
            // 旁路接收失败不能影响主聊天流的广播
        }
    }
}
