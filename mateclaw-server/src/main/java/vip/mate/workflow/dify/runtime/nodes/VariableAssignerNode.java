package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步实现 assigner 与旧版 variable-assigner 节点；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.DifySegment;
import vip.mate.workflow.dify.runtime.DifyVariablePool;

import java.util.ArrayList;
import java.util.List;

/** assigner 节点：支持 over-write / append / extend / 数值运算 / 数组移除，兼容旧版 variable-assigner。 */
public class VariableAssignerNode implements DifyNode {

    private final String nodeType;

    public VariableAssignerNode(String nodeType) {
        this.nodeType = nodeType;
    }

    @Override public String type() { return nodeType; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        DifyVariablePool pool = context.variablePool();
        JsonNode data = context.nodeData();

        if (data.path("items").isArray()) {
            for (JsonNode item : data.path("items")) {
                List<String> target = parts(item.path("variable_selector"));
                if (target.size() < 2) {
                    return DifyNodeResult.failed("assigner 缺少目标 variable_selector", "InvalidDataError");
                }
                DifySegment currentSegment = pool.get(target);
                JsonNode current = currentSegment == null ? null : currentSegment.value();
                String inputType = item.path("input_type").asText("constant");
                JsonNode value;
                if ("variable".equals(inputType)) {
                    DifySegment source = pool.get(parts(item.path("value")));
                    if (source == null) {
                        return DifyNodeResult.failed("源变量不存在: " + item.path("value"), "VariableNotFound");
                    }
                    value = source.value();
                } else {
                    value = item.path("value");
                }
                String operation = item.path("operation").asText("over-write");
                JsonNode updated = apply(current, operation, value);
                if (updated == null) {
                    return DifyNodeResult.failed("不支持的赋值操作: " + operation, "OperationNotSupported");
                }
                pool.add(target, updated);
            }
            return DifyNodeResult.success(pool.objectNode());
        }

        List<String> target = parts(data.path("assigned_variable_selector"));
        List<String> source = parts(data.path("input_variable_selector"));
        if (target.size() < 2 || source.size() < 2) {
            return DifyNodeResult.failed("旧版 variable-assigner 缺少 selector", "InvalidDataError");
        }
        DifySegment sourceSegment = pool.get(source);
        if (sourceSegment == null) {
            return DifyNodeResult.failed("源变量不存在: " + source, "VariableNotFound");
        }
        DifySegment currentSegment = pool.get(target);
        JsonNode current = currentSegment == null ? null : currentSegment.value();
        String operation = "append".equals(data.path("write_mode").asText("")) ? "append" : "over-write";
        JsonNode updated = apply(current, operation, sourceSegment.value());
        if (updated == null) {
            return DifyNodeResult.failed("旧版 write_mode 不支持: " + data.path("write_mode").asText(""), "OperationNotSupported");
        }
        pool.add(target, updated);
        return DifyNodeResult.success(pool.objectNode());
    }

    private static JsonNode apply(JsonNode current, String operation, JsonNode value) {
        return switch (operation) {
            case "over-write", "set" -> value;
            case "clear" -> zeroValue(current);
            case "append" -> append(current, value, false);
            case "extend" -> append(current, value, true);
            case "+=" -> numeric(current, value, Double::sum);
            case "-=" -> numeric(current, value, (a, b) -> a - b);
            case "*=" -> numeric(current, value, (a, b) -> a * b);
            case "/=" -> numeric(current, value, (a, b) -> b == 0 ? null : a / b);
            case "remove-first" -> removeEnd(current, true);
            case "remove-last" -> removeEnd(current, false);
            default -> null;
        };
    }

    private static JsonNode append(JsonNode current, JsonNode value, boolean extend) {
        if (current == null || !current.isArray()) {
            return null;
        }
        ArrayNode result = ((ArrayNode) current).deepCopy();
        if (extend && value.isArray()) {
            value.forEach(result::add);
        } else if (!extend) {
            result.add(value);
        } else {
            return null;
        }
        return result;
    }

    private static JsonNode removeEnd(JsonNode current, boolean first) {
        if (current == null || !current.isArray() || current.isEmpty()) {
            return null;
        }
        ArrayNode result = ((ArrayNode) current).deepCopy();
        result.remove(first ? 0 : result.size() - 1);
        return result;
    }

    private static JsonNode numeric(JsonNode current, JsonNode value, java.util.function.DoubleBinaryOperator fn) {
        if (current == null || !current.isNumber() || value == null || !value.isNumber()) {
            return null;
        }
        Double result = fn.applyAsDouble(current.asDouble(), value.asDouble());
        return result == null ? null : com.fasterxml.jackson.databind.node.DoubleNode.valueOf(result);
    }

    private static JsonNode zeroValue(JsonNode current) {
        if (current != null && current.isArray()) {
            return com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.arrayNode();
        }
        if (current != null && current.isObject()) {
            return com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();
        }
        if (current != null && current.isBoolean()) {
            return com.fasterxml.jackson.databind.node.BooleanNode.valueOf(false);
        }
        return com.fasterxml.jackson.databind.node.IntNode.valueOf(0);
    }

    private static List<String> parts(JsonNode selector) {
        List<String> result = new ArrayList<>();
        if (selector.isArray()) {
            selector.forEach(item -> result.add(item.asText()));
        }
        return result;
    }
}
