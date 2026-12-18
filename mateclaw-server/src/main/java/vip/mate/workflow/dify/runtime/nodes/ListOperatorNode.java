package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步实现 list-operator 节点：过滤、提取、排序与截断；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.DifySegment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** list-operator 节点：按 filter_by → extract_by → order_by → limit 顺序处理数组。 */
public class ListOperatorNode implements DifyNode {

    @Override public String type() { return "list-operator"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        JsonNode selector = context.nodeData().path("variable");
        DifySegment segment = context.variablePool().get(parts(selector));
        if (segment == null || segment.value() == null || !segment.value().isArray()) {
            return DifyNodeResult.failed("变量不是数组或不存在: " + selector, "InvalidVariable");
        }
        ArrayNode list = ((ArrayNode) segment.value()).deepCopy();
        if (list.isEmpty()) {
            return DifyNodeResult.success(emptyOutputs(context));
        }

        JsonNode filter = context.nodeData().path("filter_by");
        if (filter.path("enabled").asBoolean(false)) {
            List<JsonNode> kept = new ArrayList<>();
            for (JsonNode item : list) {
                boolean pass = true;
                for (JsonNode condition : filter.path("conditions")) {
                    String key = condition.path("key").asText("");
                    JsonNode actual = key.isBlank() ? item : item.path(key);
                    JsonNode expected = condition.path("value");
                    if (expected.isTextual()) {
                        expected = com.fasterxml.jackson.databind.node.TextNode.valueOf(
                                context.variablePool().renderTemplate(expected.asText()));
                    }
                    if (!DifyConditionEvaluator.evaluateWithValue(
                            actual, condition.path("comparison_operator").asText(""), expected)) {
                        pass = false;
                        break;
                    }
                }
                if (pass) {
                    kept.add(item);
                }
            }
            list = context.variablePool().arrayNode();
            kept.forEach(list::add);
        }

        JsonNode extract = context.nodeData().path("extract_by");
        if (extract.path("enabled").asBoolean(false)) {
            String serialText = context.variablePool().renderTemplate(extract.path("serial").asText("1"));
            int serial;
            try {
                serial = Integer.parseInt(serialText.trim());
            } catch (NumberFormatException e) {
                return DifyNodeResult.failed("提取序号不是数字: " + serialText, "InvalidKeyError");
            }
            if (serial < 1 || serial > list.size()) {
                return DifyNodeResult.failed("提取序号越界: " + serial, "InvalidKeyError");
            }
            ArrayNode single = context.variablePool().arrayNode();
            single.add(list.get(serial - 1));
            list = single;
        }

        JsonNode order = context.nodeData().path("order_by");
        if (order.path("enabled").asBoolean(false) && list.size() > 1) {
            String key = order.path("key").asText("");
            boolean desc = "desc".equals(order.path("value").asText(""));
            Comparator<JsonNode> comparator = Comparator.comparing(node ->
                    key.isBlank() ? node.asText() : node.path(key).asText());
            List<JsonNode> sorted = new ArrayList<>();
            list.forEach(sorted::add);
            sorted.sort(comparator);
            if (desc) {
                java.util.Collections.reverse(sorted);
            }
            list = context.variablePool().arrayNode();
            sorted.forEach(list::add);
        }

        JsonNode limit = context.nodeData().path("limit");
        if (limit.path("enabled").asBoolean(false)) {
            int size = Math.max(0, limit.path("size").asInt(list.size()));
            ArrayNode truncated = context.variablePool().arrayNode();
            for (int i = 0; i < Math.min(size, list.size()); i++) {
                truncated.add(list.get(i));
            }
            list = truncated;
        }

        ObjectNode outputs = context.variablePool().objectNode();
        outputs.set("result", list);
        outputs.set("first_record", list.isEmpty() ? context.variablePool().nullNode() : list.get(0));
        outputs.set("last_record", list.isEmpty() ? context.variablePool().nullNode() : list.get(list.size() - 1));
        return DifyNodeResult.success(outputs);
    }

    private ObjectNode emptyOutputs(DifyNodeContext context) {
        ObjectNode outputs = context.variablePool().objectNode();
        outputs.set("result", context.variablePool().arrayNode());
        outputs.set("first_record", context.variablePool().nullNode());
        outputs.set("last_record", context.variablePool().nullNode());
        return outputs;
    }

    private static List<String> parts(JsonNode selector) {
        List<String> result = new ArrayList<>();
        if (selector.isArray()) {
            selector.forEach(item -> result.add(item.asText()));
        }
        return result;
    }
}
