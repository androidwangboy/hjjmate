package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步实现 LLM 端口默认适配：按 providerId/modelId 构建 Spring AI ChatModel；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：基于 ChatModel.stream 实现流式补全，供工作流节点广播 content_delta；代码来源：AI生成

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
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import vip.mate.llm.chatmodel.ProviderChatModelFactory;
import vip.mate.llm.model.ModelConfigEntity;
import vip.mate.llm.service.ModelConfigService;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class DefaultDifyLlmPort implements DifyLlmPort {

    // 修改人:祝奔；时间：2026-12-17T09:48:54.684Z；修改原因/内容：同步 chat 增加超时常量，与流式/专家调用的 10 分钟上限保持一致；代码来源：AI生成
    private static final Duration SYNC_CHAT_TIMEOUT = Duration.ofMinutes(10);

    private final ProviderChatModelFactory chatModelFactory;
    private final ModelConfigService modelConfigService;

    @Override
    public String chat(String providerId, Long modelId, List<ChatMessage> messages, Map<String, Object> params) {
        ChatModel chatModel = chatModel(modelId);
        Prompt prompt = prompt(messages);
        // 修改人:祝奔；时间：2026-12-17T09:48:54.684Z；修改原因/内容：同步补全改用 boundedElastic + Reactor timeout 兜底，模型无响应时不再永久阻塞工作流工作线程；代码来源：AI生成
        ChatResponse response = Mono.fromCallable(() -> chatModel.call(prompt))
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(SYNC_CHAT_TIMEOUT)
                .block();
        if (response == null || response.getResult() == null
                || response.getResult().getOutput() == null) {
            throw new IllegalStateException("模型未返回有效结果");
        }
        return response.getResult().getOutput().getText();
    }

    // 修改人:祝奔；时间：2026-12-14T14:19:06.066Z；修改原因/内容：修复流式 map 返回 null 导致的 NPE：Reactor 的 map 不允许 null 值，改为先 map 拼接、后统一过滤空串；代码来源：AI生成
    @Override
    public Flux<String> chatStream(String providerId, Long modelId, List<ChatMessage> messages,
                                   Map<String, Object> params) {
        ChatModel chatModel = chatModel(modelId);
        return chatModel.stream(prompt(messages))
                .map(response -> {
                    if (response == null || response.getResult() == null
                            || response.getResult().getOutput() == null) {
                        return "";
                    }
                    String text = response.getResult().getOutput().getText();
                    return text == null ? "" : text;
                })
                .filter(text -> !text.isEmpty());
    }

    private ChatModel chatModel(Long modelId) {
        ModelConfigEntity model = modelConfigService.getModel(modelId);
        return chatModelFactory.buildFor(model, RetryTemplate.builder().maxAttempts(1).build());
    }

    private Prompt prompt(List<ChatMessage> messages) {
        List<Message> springMessages = new ArrayList<>();
        for (ChatMessage message : messages) {
            springMessages.add(switch (message.role()) {
                case "system" -> new SystemMessage(message.content());
                case "assistant" -> new AssistantMessage(message.content());
                default -> new UserMessage(message.content());
            });
        }
        return new Prompt(springMessages);
    }
}
