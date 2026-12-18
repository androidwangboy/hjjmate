package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步抽取 LLM 类节点公共的模型解析与补全调用；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:00:35.825Z；修改原因/内容：模型解析改用节点上下文中的 workspaceId；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import vip.mate.workflow.dify.runtime.DifyLlmPort;
import vip.mate.workflow.dify.service.DifyModelMappingPort;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifySegment;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** llm / question-classifier / parameter-extractor 共用的模型解析与提示词渲染。 */
public abstract class AbstractLlmNode implements vip.mate.workflow.dify.runtime.DifyNode {

    protected final DifyLlmPort llmPort;
    protected final DifyModelMappingPort mappingPort;

    protected AbstractLlmNode(DifyLlmPort llmPort, DifyModelMappingPort mappingPort) {
        this.llmPort = llmPort;
        this.mappingPort = mappingPort;
    }

    protected Optional<DifyModelMappingPort.ResolvedModel> resolveModel(DifyNodeContext context) {
        JsonNode model = context.nodeData().path("model");
        long workspaceId = context.workspaceId() == null ? 0L : context.workspaceId();
        return mappingPort.resolve(workspaceId,
                model.path("provider").asText(""), model.path("name").asText(""));
    }

    protected Map<String, Object> completionParams(DifyNodeContext context) {
        Map<String, Object> params = new LinkedHashMap<>();
        JsonNode source = context.nodeData().path("model").path("completion_params");
        source.fields().forEachRemaining(entry -> {
            JsonNode value = entry.getValue();
            if (value.isNumber()) {
                params.put(entry.getKey(), value.asDouble());
            } else if (value.isBoolean()) {
                params.put(entry.getKey(), value.asBoolean());
            } else {
                params.put(entry.getKey(), value.asText());
            }
        });
        return params;
    }

    protected List<DifyLlmPort.ChatMessage> buildMessages(DifyNodeContext context, String systemPrompt,
                                                          String userPrompt) {
        List<DifyLlmPort.ChatMessage> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.add(new DifyLlmPort.ChatMessage("system", systemPrompt));
        }
        messages.add(new DifyLlmPort.ChatMessage("user", userPrompt));
        return messages;
    }

    protected String render(DifyNodeContext context, String template) {
        return context.variablePool().renderTemplate(template == null ? "" : template);
    }

    protected String selectorText(DifyNodeContext context, JsonNode selector) {
        if (!selector.isArray()) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        selector.forEach(item -> parts.add(item.asText()));
        DifySegment segment = context.variablePool().get(parts);
        return segment == null ? "" : segment.text();
    }
}
