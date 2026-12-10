package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:23:01.687Z；修改原因/内容：第4步定义 Dify Segment 类型与类型推断；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;

/** 与 Dify SegmentType 对齐的运行时值类型。 */
public enum DifySegmentType {
    NONE,
    STRING,
    NUMBER,
    INTEGER,
    FLOAT,
    BOOLEAN,
    OBJECT,
    SECRET,
    FILE,
    ARRAY_ANY,
    ARRAY_STRING,
    ARRAY_NUMBER,
    ARRAY_OBJECT,
    ARRAY_FILE,
    ARRAY_BOOLEAN,
    GROUP;

    public static DifySegmentType infer(JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode()) {
            return NONE;
        }
        if (value.isBoolean()) {
            return BOOLEAN;
        }
        if (value.isIntegralNumber()) {
            return INTEGER;
        }
        if (value.isFloatingPointNumber()) {
            return FLOAT;
        }
        if (value.isTextual()) {
            return STRING;
        }
        if (value.isObject()) {
            return OBJECT;
        }
        if (value.isArray()) {
            if (value.isEmpty()) {
                return ARRAY_ANY;
            }
            DifySegmentType elementType = null;
            boolean mixed = false;
            for (JsonNode item : value) {
                DifySegmentType itemType = infer(item);
                if (elementType == null) {
                    elementType = itemType;
                } else if (elementType != itemType) {
                    mixed = true;
                    break;
                }
            }
            if (mixed) {
                return ARRAY_ANY;
            }
            return switch (elementType) {
                case STRING -> ARRAY_STRING;
                case INTEGER, FLOAT, NUMBER -> ARRAY_NUMBER;
                case OBJECT -> ARRAY_OBJECT;
                case FILE -> ARRAY_FILE;
                case BOOLEAN -> ARRAY_BOOLEAN;
                default -> ARRAY_ANY;
            };
        }
        return NONE;
    }

    public boolean isArray() {
        return name().startsWith("ARRAY_");
    }
}
