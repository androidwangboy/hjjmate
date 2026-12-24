package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步实现 llm 节点；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import vip.mate.workflow.dify.runtime.DifyLlmPort;
import vip.mate.workflow.dify.service.DifyModelMappingPort;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.ObjectMapperHolder;
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：引入事件回调，LLM 节点在流式运行时逐块广播正文；代码来源：AI生成
import vip.mate.workflow.dify.stream.DifyNodeEventSink;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
/** llm 节点：渲染 prompt_template，调用工作区模型，支持结构化 JSON 输出。 */
public class LlmNode extends AbstractLlmNode {

    public LlmNode(DifyLlmPort llmPort, DifyModelMappingPort mappingPort) {
        super(llmPort, mappingPort);
    }

    @Override public String type() { return "llm"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }

    // 修改人:祝奔；时间：2026-12-24T06:16:05.664Z；修改原因/内容：提示词模板按节点标题插入的变量（如 {{#code.model#}}）在服务端回退按节点 id 解析，仅覆盖 LLM 节点渲染，不影响其他节点赋值逻辑；代码来源：AI生成
    @Override
    protected String render(DifyNodeContext context, String template) {
        return context.variablePool().renderTemplateWithTitleFallback(template == null ? "" : template);
    }

    // 修改人:祝奔；时间：2026-12-24T06:32:42.085Z；修改原因/内容：抽取提示词消息构建，供执行与入参详情复用；代码来源：AI生成
    private List<DifyLlmPort.ChatMessage> buildPromptMessages(DifyNodeContext context, boolean masked) {
        List<DifyLlmPort.ChatMessage> messages = new ArrayList<>();
        JsonNode template = context.nodeData().path("prompt_template");
        if (template.isArray()) {
            for (JsonNode message : template) {
                String text = message.path("text").asText("");
                messages.add(new DifyLlmPort.ChatMessage(
                        message.path("role").asText("user"), renderMessage(context, text, masked)));
            }
        } else if (template.isObject() && template.has("text")) {
            messages.add(new DifyLlmPort.ChatMessage("user",
                    renderMessage(context, template.path("text").asText(""), masked)));
        }
        return messages;
    }

    private String renderMessage(DifyNodeContext context, String text, boolean masked) {
        return masked
                ? context.variablePool().renderTemplateMasked(text == null ? "" : text, true)
                : render(context, text);
    }

    // 修改人:祝奔；时间：2026-12-24T06:32:42.085Z；修改原因/内容：记录渲染后的系统/用户提示词到节点入参快照，供运行详情展示；代码来源：AI生成
    @Override
    public JsonNode inputDetails(DifyNodeContext context) {
        List<DifyLlmPort.ChatMessage> messages = buildPromptMessages(context, true);
        if (messages.isEmpty()) {
            return null;
        }
        ArrayNode promptMessages = ObjectMapperHolder.MAPPER.createArrayNode();
        for (DifyLlmPort.ChatMessage message : messages) {
            promptMessages.addObject()
                    .put("role", message.role() == null ? "user" : message.role())
                    .put("text", message.content() == null ? "" : message.content());
        }
        return promptMessages;
    }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        Optional<DifyModelMappingPort.ResolvedModel> resolved = resolveModel(context);
        if (resolved.isEmpty()) {
            return DifyNodeResult.failed("模型未映射到工作区模型配置", "ModelMappingMissing");
        }

        List<DifyLlmPort.ChatMessage> messages = buildPromptMessages(context, false);
        if (messages.isEmpty()) {
            return DifyNodeResult.failed("llm 节点缺少 prompt_template", "InvalidPrompt");
        }

        String answer;
        try {
            // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：有事件回调时走 ChatModel.stream 逐块广播，同步路径仍用聚合调用；代码来源：AI生成
            if (context.sink() == null || context.sink() == DifyNodeEventSink.NOOP) {
                answer = llmPort.chat(resolved.get().providerId(), resolved.get().modelId(),
                        messages, completionParams(context));
            } else {
                StringBuilder streamed = new StringBuilder();
                // 修改人:祝奔；时间：2026-12-15T01:19:59.000Z；修改原因/内容：流式链接入停止信号，停止时立即取消上游订阅并解除 blockLast 阻塞；代码来源：AI生成
                llmPort.chatStream(resolved.get().providerId(), resolved.get().modelId(),
                                messages, completionParams(context))
                        .takeUntilOther(context.sink().stopSignal())
                        .doOnNext(chunk -> {
                            if (chunk != null && !chunk.isEmpty()) {
                                streamed.append(chunk);
                                context.sink().contentDelta(context.nodeId(), chunk);
                            }
                        })
                        .blockLast(Duration.ofMinutes(10));
                answer = streamed.toString();
            }
        } catch (Exception e) {
            log.error("模型调用失败：", e);
            return DifyNodeResult.failed("模型调用失败: " + e.getMessage(), "ModelInvocationError");
        }

        ObjectNode outputs = context.variablePool().objectNode();
        outputs.put("text", answer);
        JsonNode schema = context.nodeData().path("structured_output");
        boolean structured = context.nodeData().path("structured_output_enabled").asBoolean(false)
                && schema.isObject() && !schema.isEmpty();
        if (structured) {
            try {
                JsonNode parsed = ObjectMapperHolder.MAPPER.readTree(answer);
                if (!parsed.isObject()) {
                    return DifyNodeResult.failed("结构化输出不是 JSON 对象", "StructuredOutputError");
                }
                parsed.fields().forEachRemaining(entry -> outputs.set(entry.getKey(), entry.getValue()));
            } catch (Exception e) {
                return DifyNodeResult.failed("结构化输出解析失败: " + e.getMessage(), "StructuredOutputError");
            }
        }
        return DifyNodeResult.success(outputs);
    }
}
