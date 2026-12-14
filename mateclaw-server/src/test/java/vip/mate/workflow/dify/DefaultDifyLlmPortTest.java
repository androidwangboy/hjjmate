package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-14T14:19:06.066Z；修改原因/内容：回归验证流式响应含空 chunk 时不再因 Reactor map 返回 null 抛 NPE；代码来源：AI生成

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.retry.support.RetryTemplate;
import reactor.core.publisher.Flux;
import vip.mate.llm.chatmodel.ProviderChatModelFactory;
import vip.mate.llm.model.ModelConfigEntity;
import vip.mate.llm.service.ModelConfigService;
import vip.mate.workflow.dify.runtime.DefaultDifyLlmPort;
import vip.mate.workflow.dify.runtime.DifyLlmPort;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultDifyLlmPortTest {

    private static final List<DifyLlmPort.ChatMessage> MESSAGES =
            List.of(new DifyLlmPort.ChatMessage("user", "hi"));

    @Test
    void chatStreamSkipsNullAndEmptyChunksWithoutNpe() {
        ProviderChatModelFactory factory = mock(ProviderChatModelFactory.class);
        ModelConfigService modelService = mock(ModelConfigService.class);
        ChatModel chatModel = mock(ChatModel.class);
        ModelConfigEntity model = new ModelConfigEntity();

        when(modelService.getModel(1L)).thenReturn(model);
        when(factory.buildFor(any(ModelConfigEntity.class), any(RetryTemplate.class))).thenReturn(chatModel);

        // 生产中的"空 chunk"是 ChatResponse 非 null，但 result/output/text 为空，而非 Flux 元素为 null
        ChatResponse nullText = new ChatResponse(List.of(new Generation(new AssistantMessage((String) null))));
        ChatResponse emptyResponse = new ChatResponse(List.of());
        ChatResponse normal = new ChatResponse(List.of(new Generation(new AssistantMessage("你好"))));
        when(chatModel.stream(any(Prompt.class))).thenReturn(Flux.just(nullText, emptyResponse, normal));

        DefaultDifyLlmPort port = new DefaultDifyLlmPort(factory, modelService);
        List<String> chunks = port.chatStream("p", 1L, MESSAGES, Map.of()).collectList().block();

        assertEquals(List.of("你好"), chunks);
    }
}
