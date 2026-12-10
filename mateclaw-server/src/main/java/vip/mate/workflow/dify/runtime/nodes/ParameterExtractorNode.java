package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步实现 parameter-extractor 节点；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyLlmPort;
import vip.mate.workflow.dify.service.DifyModelMappingPort;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.ObjectMapperHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** parameter-extractor 节点：用提示词工程让模型返回 JSON，并做数量/类型转换校验。 */
public class ParameterExtractorNode extends AbstractLlmNode {

    public ParameterExtractorNode(DifyLlmPort llmPort, DifyModelMappingPort mappingPort) {
        super(llmPort, mappingPort);
    }

    @Override public String type() { return "parameter-extractor"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        Optional<DifyModelMappingPort.ResolvedModel> resolved = resolveModel(context);
        if (resolved.isEmpty()) {
            return DifyNodeResult.failed("模型未映射到工作区模型配置", "ModelMappingMissing");
        }

        JsonNode parameters = context.nodeData().path("parameters");
        if (!parameters.isArray() || parameters.isEmpty()) {
            return DifyNodeResult.failed("参数提取节点缺少 parameters", "InvalidParameters");
        }
        String query = selectorText(context, context.nodeData().path("query"));
        StringBuilder prompt = new StringBuilder();
        String instruction = render(context, context.nodeData().path("instruction").asText(""));
        if (!instruction.isBlank()) {
            prompt.append(instruction).append("\n\n");
        }
        prompt.append("从文本中提取以下参数，只输出 JSON 对象：\n");
        for (JsonNode parameter : parameters) {
            prompt.append("- ").append(parameter.path("name").asText(""))
                    .append(" (").append(parameter.path("type").asText("string"))
                    .append("): ").append(parameter.path("description").asText("")).append("\n");
        }
        prompt.append("\n文本：").append(query);

        ObjectNode outputs = context.variablePool().objectNode();
        try {
            String answer = llmPort.chat(resolved.get().providerId(), resolved.get().modelId(),
                    buildMessages(context, "你是参数提取器，只输出合法 JSON。", prompt.toString()),
                    completionParams(context));
            JsonNode parsed = parseJson(answer);
            if (parsed == null || !parsed.isObject()) {
                throw new IllegalArgumentException("模型未返回 JSON 对象");
            }
            int present = 0;
            for (JsonNode parameter : parameters) {
                String name = parameter.path("name").asText("");
                if (name.isBlank() || !parsed.has(name)) {
                    continue;
                }
                outputs.set(name, convert(parsed.get(name), parameter.path("type").asText("string")));
                present++;
            }
            if (present != parameters.size()) {
                outputs.removeAll();
                outputs.put("__is_success", 0);
                outputs.put("__reason", "提取参数数量不匹配");
            } else {
                outputs.put("__is_success", 1);
                outputs.put("__reason", "");
            }
        } catch (Exception e) {
            outputs.removeAll();
            outputs.put("__is_success", 0);
            outputs.put("__reason", e.getMessage() == null ? "提取失败" : e.getMessage());
        }
        return DifyNodeResult.success(outputs);
    }

    private static JsonNode parseJson(String answer) throws Exception {
        if (answer == null) {
            return null;
        }
        String text = answer.trim();
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        return ObjectMapperHolder.MAPPER.readTree(text.substring(start, end + 1));
    }

    private static JsonNode convert(JsonNode value, String type) {
        return switch (type) {
            case "number" -> value.isNumber() ? value
                    : ObjectMapperHolder.MAPPER.getNodeFactory().numberNode(value.asDouble());
            case "boolean" -> value.isBoolean() ? value
                    : ObjectMapperHolder.MAPPER.getNodeFactory().booleanNode(Boolean.parseBoolean(value.asText()));
            default -> value.isTextual() ? value
                    : ObjectMapperHolder.MAPPER.getNodeFactory().textNode(value.asText());
        };
    }
}
