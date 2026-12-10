package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步实现 template-transform 节点；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.DifySegment;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** template-transform 节点：把 value_selector 绑定为 Jinja 风格 {{ var }} 变量并渲染模板。 */
public class TemplateTransformNode implements DifyNode {

    private static final Pattern VARIABLE = Pattern.compile("\\{\\{\\s*([a-zA-Z_][a-zA-Z0-9_]*)\\s*\\}\\}");
    private static final int MAX_OUTPUT_LENGTH = 400_000;

    @Override public String type() { return "template-transform"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        Map<String, String> values = new HashMap<>();
        for (JsonNode variable : context.nodeData().path("variables")) {
            String name = variable.path("variable").asText("");
            JsonNode selector = variable.path("value_selector");
            if (name.isBlank() || !selector.isArray()) {
                continue;
            }
            DifySegment segment = context.variablePool().get(selectorParts(selector));
            values.put(name, segment == null ? "" : segment.text());
        }

        String template = context.nodeData().path("template").asText("");
        Matcher matcher = VARIABLE.matcher(template);
        StringBuilder rendered = new StringBuilder();
        int cursor = 0;
        while (matcher.find()) {
            rendered.append(template, cursor, matcher.start());
            rendered.append(values.getOrDefault(matcher.group(1), ""));
            cursor = matcher.end();
        }
        rendered.append(template.substring(cursor));

        if (rendered.length() > MAX_OUTPUT_LENGTH) {
            return DifyNodeResult.failed("模板输出超过 " + MAX_OUTPUT_LENGTH + " 字符", "OutputTooLong");
        }
        ObjectNode outputs = context.variablePool().objectNode();
        outputs.put("output", rendered.toString());
        return DifyNodeResult.success(outputs);
    }

    private static java.util.List<String> selectorParts(JsonNode selector) {
        java.util.List<String> parts = new java.util.ArrayList<>();
        selector.forEach(item -> parts.add(item.asText()));
        return parts;
    }
}
