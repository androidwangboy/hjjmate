package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步定义 LLM 调用端口，供 llm/分类器/参数提取节点共用；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：新增流式补全方法并保留同步 chat 兼容包装；代码来源：AI生成

import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

/** Dify LLM 节点与项目 Spring AI 能力之间的适配端口。 */
public interface DifyLlmPort {

    record ChatMessage(String role, String content) {
    }

    /** 同步文本补全；params 承载 completion_params（temperature/max_tokens 等）。 */
    String chat(String providerId, Long modelId, List<ChatMessage> messages, Map<String, Object> params);

    /**
     * 流式文本补全；默认实现回退到同步结果，保证既有打桩实现无需改动。
     */
    default Flux<String> chatStream(String providerId, Long modelId, List<ChatMessage> messages,
                                    Map<String, Object> params) {
        String answer = chat(providerId, modelId, messages, params);
        return answer == null ? Flux.empty() : Flux.just(answer);
    }
}
