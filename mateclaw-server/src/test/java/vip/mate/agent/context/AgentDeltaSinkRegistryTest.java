package vip.mate.agent.context;

// 修改人:祝奔；时间：2026-12-14T14:11:35.718Z；修改原因/内容：验证专家逐字增量能按 conversationId 旁路送达，且不影响其它会话；代码来源：AI生成

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AgentDeltaSinkRegistryTest {

    @Test
    void emitsLiveDeltasOnlyToRegisteredConversationAndStopsAfterUnregister() {
        String conversationId = "dify-agent-test-conversation";
        List<String> received = new ArrayList<>();
        AgentDeltaSinkRegistry.register(conversationId,
                (eventName, delta) -> received.add(eventName + ":" + delta));
        try {
            AgentDeltaSinkRegistry.emit(conversationId, "content_delta", "你");
            AgentDeltaSinkRegistry.emit(conversationId, "content_delta", "好");
            AgentDeltaSinkRegistry.emit(conversationId, "thinking_delta", "思考");
            AgentDeltaSinkRegistry.emit("another-conversation", "content_delta", "不应收到");

            assertEquals(List.of("content_delta:你", "content_delta:好", "thinking_delta:思考"), received);
        } finally {
            AgentDeltaSinkRegistry.unregister(conversationId);
        }

        AgentDeltaSinkRegistry.emit(conversationId, "content_delta", "注销后不应收到");
        assertEquals(3, received.size());
    }
}
