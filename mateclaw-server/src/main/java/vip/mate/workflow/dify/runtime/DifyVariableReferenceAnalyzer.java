package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:23:01.687Z；修改原因/内容：第4步实现节点变量依赖分析，提取模板 selector 与显式 value_selector 并推导上游节点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:28:11.140Z；修改原因/内容：补齐 variable_selector 字段名；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 在节点执行前分析其 data 中引用的变量，确定依赖的上游节点。 */
public final class DifyVariableReferenceAnalyzer {

    /** Dify 节点 data 中常见的显式 selector 字段。 */
    private static final Set<String> SELECTOR_FIELDS = Set.of(
            "value_selector", "variable_selector", "query_variable_selector", "input_variable_selector",
            "assigned_variable_selector", "variable", "query");

    private static final Set<String> RESERVED_PREFIXES = Set.of(
            DifyVariablePool.SYSTEM, DifyVariablePool.ENV, DifyVariablePool.CONVERSATION);

    private DifyVariableReferenceAnalyzer() {
    }

    public record DifyVariableReferences(List<String> selectors, Set<String> upstreamNodeIds) {
        public boolean isEmpty() {
            return selectors.isEmpty();
        }
    }

    public static DifyVariableReferences analyze(JsonNode nodeData) {
        Set<String> selectors = new LinkedHashSet<>();
        if (nodeData != null) {
            walk(nodeData, selectors);
        }
        Set<String> upstream = new LinkedHashSet<>();
        for (String selector : selectors) {
            String prefix = selector.split("\\.", 2)[0];
            if (!RESERVED_PREFIXES.contains(prefix)) {
                upstream.add(prefix);
            }
        }
        return new DifyVariableReferences(List.copyOf(selectors), Set.copyOf(upstream));
    }

    private static void walk(JsonNode node, Set<String> selectors) {
        if (node == null || node.isNull()) {
            return;
        }
        if (node.isObject()) {
            node.fields().forEachRemaining(entry -> {
                String field = entry.getKey();
                JsonNode value = entry.getValue();
                if (SELECTOR_FIELDS.contains(field) && value.isArray()) {
                    List<String> parts = new ArrayList<>();
                    for (JsonNode item : value) {
                        if (item.isTextual()) {
                            parts.add(item.asText());
                        } else {
                            parts.clear();
                            break;
                        }
                    }
                    if (parts.size() >= 2) {
                        selectors.add(String.join(".", parts));
                    }
                }
                walk(value, selectors);
            });
            return;
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                walk(item, selectors);
            }
            return;
        }
        if (node.isTextual()) {
            for (List<String> selector : DifyVariablePool.extractSelectors(node.asText())) {
                selectors.add(String.join(".", selector));
            }
        }
    }
}
