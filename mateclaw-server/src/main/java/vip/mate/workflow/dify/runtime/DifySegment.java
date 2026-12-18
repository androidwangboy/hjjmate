package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:23:01.687Z；修改原因/内容：第4步实现 Dify Segment 值封装与文本化规则；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.NullNode;

/** 与 Dify Segment 对齐的不可变值封装：类型 + 原始 JsonNode 值 + 文本化输出。 */
public record DifySegment(DifySegmentType valueType, JsonNode value) {

    public static DifySegment of(JsonNode value) {
        return new DifySegment(DifySegmentType.infer(value), value == null ? NullNode.getInstance() : value);
    }

    public static DifySegment of(JsonNode value, DifySegmentType forcedType) {
        return new DifySegment(forcedType, value == null ? NullNode.getInstance() : value);
    }

    /** Dify Segment.text：对象与数组输出 JSON，空数组输出空串，其余按 asText。 */
    public String text() {
        if (value == null || value.isNull()) {
            return "";
        }
        return switch (valueType) {
            case OBJECT, FILE -> value.toString();
            case ARRAY_ANY, ARRAY_STRING, ARRAY_NUMBER, ARRAY_OBJECT, ARRAY_FILE, ARRAY_BOOLEAN ->
                    value.isEmpty() ? "" : value.toString();
            default -> value.asText();
        };
    }

    public Object toObject() {
        return value;
    }
}
