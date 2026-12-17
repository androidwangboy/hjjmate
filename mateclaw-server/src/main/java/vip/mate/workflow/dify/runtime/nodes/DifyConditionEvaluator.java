package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步实现 Dify if-else 比较运算符与 and/or 短路求值；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:47:52.371Z；修改原因/内容：条件求值改为由变量池解析 selector 并渲染期望值模板；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import vip.mate.workflow.dify.runtime.DifySegment;
import vip.mate.workflow.dify.runtime.DifyVariablePool;

import java.util.ArrayList;
import java.util.List;
// 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：数值比较使用 IntPredicate 统一处理不可比较场景；代码来源：AI生成
import java.util.function.IntPredicate;

/** Dify ConditionProcessor 的 Java 精简实现：覆盖全部比较运算符与 and/or 组合。 */
public final class DifyConditionEvaluator {

    // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：修正条件求值语义：嵌套子条件递归深度上限，防止超深配置触发 StackOverflowError；代码来源：AI生成
    private static final int MAX_CONDITION_DEPTH = 20;

    private DifyConditionEvaluator() {
    }

    public static boolean evaluateGroup(JsonNode conditions, String operator, DifyVariablePool pool) {
        return evaluateGroup(conditions, operator, pool, 0);
    }

    private static boolean evaluateGroup(JsonNode conditions, String operator, DifyVariablePool pool, int depth) {
        if (conditions == null || !conditions.isArray() || conditions.isEmpty()) {
            return false;
        }
        if (depth > MAX_CONDITION_DEPTH) {
            return false;
        }
        boolean and = !"or".equalsIgnoreCase(operator);
        for (JsonNode condition : conditions) {
            boolean result = evaluateCondition(condition, pool, depth);
            if (and && !result) {
                return false;
            }
            if (!and && result) {
                return true;
            }
        }
        return and;
    }

    private static boolean evaluateCondition(JsonNode condition, DifyVariablePool pool, int depth) {
        JsonNode sub = condition.path("sub_variable_condition");
        if (sub.isObject() && sub.path("conditions").isArray()) {
            return evaluateGroup(sub.path("conditions"), sub.path("logical_operator").asText("and"), pool, depth + 1);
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

    // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：未知运算符不再抛异常导致整轮失败，归一化为 false；同时兼容常见别名写法；代码来源：AI生成
    public static boolean evaluateWithValue(JsonNode value, String operator, JsonNode expected) {
        String op = normalizeOperator(operator);
        if (op == null) {
            return false;
        }
        return switch (op) {
            case "contains" -> contains(value, expected);
            case "not contains" -> !contains(value, expected);
            case "start with" -> startsWith(value, expected);
            case "end with" -> endsWith(value, expected);
            // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：is/is not 对 null 语义对称——缺失值 is 为 false、is not 为 true；代码来源：AI生成
            case "is" -> value != null && !value.isNull() && sameScalar(value, expected);
            case "is not" -> value == null || value.isNull() || !sameScalar(value, expected);
            case "empty" -> isEmpty(value);
            case "not empty" -> !isEmpty(value);
            case "=" -> numberEquals(value, expected, false);
            case "≠" -> !numberEquals(value, expected, false);
            // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：数值大小比较对不可解析值统一返回 false，避免哨兵导致 >/< 一方恒真；代码来源：AI生成
            case ">" -> compare(value, expected, c -> c > 0);
            case "<" -> compare(value, expected, c -> c < 0);
            case "≥" -> compare(value, expected, c -> c >= 0);
            case "≤" -> compare(value, expected, c -> c <= 0);
            case "null" -> value == null || value.isNull() || value.isMissingNode();
            case "not null" -> value != null && !value.isNull() && !value.isMissingNode();
            case "in" -> in(value, expected);
            case "not in" -> !in(value, expected);
            case "all of" -> allOf(value, expected);
            case "exists" -> value != null && !value.isNull() && !value.isMissingNode();
            case "not exists" -> value == null || value.isNull() || value.isMissingNode();
            // 未知运算符按不匹配处理，避免脏配置触发节点异常拖垮整个运行
            default -> false;
        };
    }

    // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：运算符别名归一：兼容 ASCII 与 Unicode 比较符及常见英文别名；代码来源：AI生成
    private static String normalizeOperator(String operator) {
        if (operator == null || operator.isBlank()) {
            return null;
        }
        return switch (operator.trim().toLowerCase()) {
            case "==", "=", "eq", "equal", "equals" -> "=";
            case "!=", "≠", "neq", "not equal" -> "≠";
            case ">=", "≥", "gte" -> "≥";
            case "<=", "≤", "lte" -> "≤";
            case ">", "gt" -> ">";
            case "<", "lt" -> "<";
            case "starts with", "start with" -> "start with";
            case "ends with", "end with" -> "end with";
            case "not contains", "does not contain" -> "not contains";
            case "in" -> "in";
            case "not in" -> "not in";
            case "contains" -> "contains";
            case "all of" -> "all of";
            case "is" -> "is";
            case "is not" -> "is not";
            case "empty", "is empty" -> "empty";
            case "not empty", "is not empty" -> "not empty";
            case "null", "is null" -> "null";
            case "not null", "is not null" -> "not null";
            case "exists" -> "exists";
            case "not exists" -> "not exists";
            default -> operator.trim();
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

    // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：修正 in 语义——文本按逗号分隔集合做精确成员判断，
    //   不再用子串包含（"1" in "10" 曾误判为 true）；数值成员按数值比较；代码来源：AI生成
    private static boolean in(JsonNode value, JsonNode expected) {
        if (expected == null || value == null || value.isNull()) {
            return false;
        }
        if (expected.isArray()) {
            for (JsonNode item : expected) {
                if (item.equals(value) || scalarEquals(value, item)) {
                    return true;
                }
            }
            return false;
        }
        String expectedText = text(expected);
        String valueText = text(value);
        if (expectedText == null || valueText == null) {
            return false;
        }
        // Dify 允许 "a,b,c" 形式的文本集合；逐项 trim 后精确比较。
        for (String token : expectedText.split(",")) {
            String candidate = token.trim();
            if (!candidate.isEmpty() && (candidate.equals(valueText) || numericEqualsText(value, candidate))) {
                return true;
            }
        }
        return false;
    }

    private static boolean numericEqualsText(JsonNode value, String candidate) {
        Double number = parseNumber(value);
        if (number == null) {
            return false;
        }
        try {
            return Double.compare(number, Double.parseDouble(candidate)) == 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static boolean scalarEquals(JsonNode left, JsonNode right) {
        if (left == null || right == null) {
            return false;
        }
        if (left.isNumber() && right.isNumber()) {
            return parseNumber(left) != null && parseNumber(left).equals(parseNumber(right));
        }
        String a = text(left);
        String b = text(right);
        return a != null && a.equals(b);
    }

    private static boolean startsWith(JsonNode value, JsonNode expected) {
        String a = text(value);
        String b = text(expected);
        return a != null && b != null && a.startsWith(b);
    }

    private static boolean endsWith(JsonNode value, JsonNode expected) {
        String a = text(value);
        String b = text(expected);
        return a != null && b != null && a.endsWith(b);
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

    // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：数值比较改为严格解析——Jackson asDouble() 对非数字文本返回 0，
    //   会把 "abc">"0" 之类误判；改为解析失败返回 null，比较方按不可比较处理；代码来源：AI生成
    private static Double parseNumber(JsonNode node) {
        if (node == null || node.isNull() || node.isBoolean() || node.isContainerNode()) {
            return null;
        }
        if (node.isNumber()) {
            return node.doubleValue();
        }
        if (node.isTextual()) {
            try {
                return Double.parseDouble(node.asText().trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private static boolean numberEquals(JsonNode value, JsonNode expected, boolean unused) {
        if (value == null || value.isNull() || expected == null) {
            return false;
        }
        if (value.isBoolean()) {
            return value.asBoolean() == expected.asBoolean();
        }
        Double left = parseNumber(value);
        Double right = parseNumber(expected);
        return left != null && right != null && Double.compare(left, right) == 0;
    }

    private static boolean compare(JsonNode value, JsonNode expected, IntPredicate predicate) {
        Double left = parseNumber(value);
        Double right = parseNumber(expected);
        if (left == null || right == null) {
            // 不可比较（非数字文本/缺失）时所有大小比较均返回 false，避免类型不匹配得出错误分支。
            return false;
        }
        return predicate.test(Double.compare(left, right));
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
