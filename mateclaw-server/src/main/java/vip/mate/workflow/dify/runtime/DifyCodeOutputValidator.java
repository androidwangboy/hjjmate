package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步实现 Code 节点输出 schema 校验（对齐 Dify _transform_result）；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;

/** 按 Dify CodeNodeData.outputs schema 校验返回值，递归检查 children。 */
public final class DifyCodeOutputValidator {

    private DifyCodeOutputValidator() {
    }

    public static void validate(JsonNode result, JsonNode schema) {
        if (schema == null || !schema.isObject() || schema.isEmpty()) {
            return;
        }
        if (result == null || !result.isObject()) {
            throw new IllegalArgumentException("Code 节点返回值必须是对象");
        }
        schema.fields().forEachRemaining(entry -> {
            String name = entry.getKey();
            JsonNode config = entry.getValue();
            if (!result.has(name)) {
                throw new IllegalArgumentException("Code 节点缺少输出: " + name);
            }
            JsonNode value = result.get(name);
            String type = config.path("type").asText("");
            if (value.isNull()) {
                return;
            }
            switch (type) {
                case "string" -> {
                    if (!value.isTextual()) {
                        throw new IllegalArgumentException("输出 " + name + " 应为 string");
                    }
                }
                case "number" -> {
                    if (!value.isNumber()) {
                        throw new IllegalArgumentException("输出 " + name + " 应为 number");
                    }
                }
                case "boolean" -> {
                    if (!value.isBoolean()) {
                        throw new IllegalArgumentException("输出 " + name + " 应为 boolean");
                    }
                }
                case "object" -> {
                    if (!value.isObject()) {
                        throw new IllegalArgumentException("输出 " + name + " 应为 object");
                    }
                    validate(value, config.path("children"));
                }
                case "array[string]" -> assertArray(name, value, JsonNode::isTextual);
                case "array[number]" -> assertArray(name, value, JsonNode::isNumber);
                case "array[boolean]" -> assertArray(name, value, JsonNode::isBoolean);
                case "array[object]" -> {
                    assertArray(name, value, JsonNode::isObject);
                    if (config.has("children")) {
                        value.forEach(item -> validate(item, config.path("children")));
                    }
                }
                default -> throw new IllegalArgumentException("不支持的输出类型: " + type);
            }
        });
    }

    private static void assertArray(String name, JsonNode value, java.util.function.Predicate<JsonNode> predicate) {
        if (!value.isArray()) {
            throw new IllegalArgumentException("输出 " + name + " 应为数组");
        }
        for (JsonNode item : value) {
            if (!item.isNull() && !predicate.test(item)) {
                throw new IllegalArgumentException("输出 " + name + " 的数组元素类型不匹配");
            }
        }
    }
}
