package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步实现 Dify if-else 比较运算符与 and/or 短路求值；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:47:52.371Z；修改原因/内容：条件求值改为由变量池解析 selector 并渲染期望值模板；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import vip.mate.workflow.dify.runtime.DifySegment;
import vip.mate.workflow.dify.runtime.DifyVariablePool;

import java.util.ArrayList;
import java.util.List;

/** Dify ConditionProcessor 的 Java 精简实现：覆盖全部比较运算符与 and/or 组合。 */
public final class DifyConditionEvaluator {

    private DifyConditionEvaluator() {
    }

    public static boolean evaluateGroup(JsonNode conditions, String operator, DifyVariablePool pool) {
        if (conditions == null || !conditions.isArray() || conditions.isEmpty()) {
            return false;
        }
        boolean and = !"or".equalsIgnoreCase(operator);
        for (JsonNode condition : conditions) {
            boolean result = evaluateCondition(condition, pool);
            if (and && !result) {
                return false;
            }
            if (!and && result) {
                return true;
            }
        }
        return and;
    }

    private static boolean evaluateCondition(JsonNode condition, DifyVariablePool pool) {
        JsonNode sub = condition.path("sub_variable_condition");
        if (sub.isObject() && sub.path("conditions").isArray()) {
            return evaluateGroup(sub.path("conditions"), sub.path("logical_operator").asText("and"), pool);
        }
        JsonNode selector = condition.path("variable_selector");
        if (!selector.isArray() || selector.size() < 2) {
            return false;
        }
        List<String> parts = new ArrayList<>();
        selector.forEach(item -> parts.add(item.asText()));
        DifySegment segment = pool.get(parts);
        JsonNode actual = segment == null ? null : segment.value();
        JsonNode expected = condition.path("value");
        if (expected.isTextual()) {
            List<String> missing = new ArrayList<>();
            String rendered = pool.renderTemplate(expected.asText(), missing);
            if (missing.isEmpty()) {
                expected = com.fasterxml.jackson.databind.node.TextNode.valueOf(rendered);
            }
        }
        return evaluateWithValue(actual, condition.path("comparison_operator").asText(""), expected);
    }

    public static boolean evaluateWithValue(JsonNode value, String operator, JsonNode expected) {
        if (operator == null || operator.isBlank()) {
            return false;
        }
        return switch (operator) {
            case "contains" -> contains(value, expected);
            case "not contains" -> !contains(value, expected);
            case "start with" -> text(value) != null && expected != null && text(value).startsWith(text(expected));
            case "end with" -> text(value) != null && expected != null && text(value).endsWith(text(expected));
            case "is" -> value != null && !value.isNull() && sameScalar(value, expected);
            case "is not" -> value != null && !value.isNull() && !sameScalar(value, expected);
            case "empty" -> isEmpty(value);
            case "not empty" -> !isEmpty(value);
            case "=" -> numberEquals(value, expected, false);
            case "≠" -> !numberEquals(value, expected, false);
            case ">" -> numberCompare(value, expected) > 0;
            case "<" -> numberCompare(value, expected) < 0;
            case "≥" -> numberCompare(value, expected) >= 0;
            case "≤" -> numberCompare(value, expected) <= 0;
            case "null" -> value == null || value.isNull() || value.isMissingNode();
            case "not null" -> value != null && !value.isNull() && !value.isMissingNode();
            case "in" -> in(value, expected);
            case "not in" -> !in(value, expected);
            case "all of" -> allOf(value, expected);
            case "exists" -> value != null && !value.isNull() && !value.isMissingNode();
            case "not exists" -> value == null || value.isNull() || value.isMissingNode();
            default -> throw new IllegalArgumentException("不支持的比较运算符: " + operator);
        };
    }

    private static boolean contains(JsonNode value, JsonNode expected) {
        if (value == null || value.isNull()) {
            return false;
        }
        if (value.isTextual()) {
            return expected != null && value.asText().contains(expected.asText());
        }
        if (value.isArray()) {
            for (JsonNode item : value) {
                if (item.equals(expected)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean in(JsonNode value, JsonNode expected) {
        if (expected != null && expected.isArray()) {
            for (JsonNode item : expected) {
                if (item.equals(value)) {
                    return true;
                }
            }
            return false;
        }
        return expected != null && expected.isTextual() && text(value) != null
                && expected.asText().contains(text(value));
    }

    private static boolean allOf(JsonNode value, JsonNode expected) {
        if (value == null || !value.isArray() || expected == null || !expected.isArray()) {
            return false;
        }
        List<JsonNode> actual = new ArrayList<>();
        value.forEach(actual::add);
        for (JsonNode item : expected) {
            if (!actual.contains(item)) {
                return false;
            }
        }
        return true;
    }

    private static boolean sameScalar(JsonNode value, JsonNode expected) {
        if (expected == null) {
            return false;
        }
        if (value.isBoolean() || expected.isBoolean()) {
            return value.asBoolean() == expected.asBoolean();
        }
        return text(value) != null && text(value).equals(text(expected));
    }

    private static boolean numberEquals(JsonNode value, JsonNode expected, boolean unused) {
        if (value == null || value.isNull() || expected == null) {
            return false;
        }
        if (value.isBoolean()) {
            return value.asBoolean() == expected.asBoolean();
        }
        try {
            return Double.compare(value.asDouble(), Double.parseDouble(expected.asText())) == 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static int numberCompare(JsonNode value, JsonNode expected) {
        if (value == null || value.isNull() || expected == null) {
            return Integer.MIN_VALUE;
        }
        try {
            return Double.compare(value.asDouble(), Double.parseDouble(expected.asText()));
        } catch (NumberFormatException e) {
            return Integer.MIN_VALUE;
        }
    }

    private static boolean isEmpty(JsonNode value) {
        return value == null || value.isNull() || value.isMissingNode()
                || (value.isTextual() && value.asText().isEmpty())
                || (value.isArray() && value.isEmpty())
                || (value.isObject() && value.isEmpty());
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() ? null : node.asText();
    }
}
