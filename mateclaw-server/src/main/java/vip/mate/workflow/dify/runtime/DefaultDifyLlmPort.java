package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步实现 LLM 端口默认适配：按 providerId/modelId 构建 Spring AI ChatModel；代码来源：AI生成

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.stereotype.Component;
import vip.mate.llm.chatmodel.ProviderChatModelFactory;
import vip.mate.llm.model.ModelConfigEntity;
import vip.mate.llm.service.ModelConfigService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class DefaultDifyLlmPort implements DifyLlmPort {

    private final ProviderChatModelFactory chatModelFactory;
    private final ModelConfigService modelConfigService;

    @Override
    public String chat(String providerId, Long modelId, List<ChatMessage> messages, Map<String, Object> params) {
        ModelConfigEntity model = modelConfigService.getModel(modelId);
        ChatModel chatModel = chatModelFactory.buildFor(model, RetryTemplate.builder().maxAttempts(1).build());

        List<Message> springMessages = new ArrayList<>();
        for (ChatMessage message : messages) {
            springMessages.add(switch (message.role()) {
                case "system" -> new SystemMessage(message.content());
                case "assistant" -> new AssistantMessage(message.content());
                default -> new UserMessage(message.content());
            });
        }

        Prompt prompt = new Prompt(springMessages);
        ChatResponse response = chatModel.call(prompt);
        if (response == null || response.getResult() == null
                || response.getResult().getOutput() == null) {
            throw new IllegalStateException("模型未返回有效结果");
        }
        return response.getResult().getOutput().getText();
    }
}
