package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步实现 variable-aggregator 节点；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.DifySegment;

import java.util.ArrayList;
import java.util.List;

/** variable-aggregator 节点：取第一个命中变量；开启分组时按 group_name 聚合。 */
public class VariableAggregatorNode implements DifyNode {

    @Override public String type() { return "variable-aggregator"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        ObjectNode outputs = context.variablePool().objectNode();
        JsonNode advanced = context.nodeData().path("advanced_settings");
        boolean grouped = advanced.path("group_enabled").asBoolean(false);

        if (!grouped) {
            for (JsonNode selector : context.nodeData().path("variables")) {
                DifySegment segment = context.variablePool().get(parts(selector));
                if (segment != null) {
                    outputs.set("output", segment.value().deepCopy());
                    break;
                }
            }
            return DifyNodeResult.success(outputs);
        }

        for (JsonNode group : advanced.path("groups")) {
            String groupName = group.path("group_name").asText("");
            if (groupName.isBlank()) {
                continue;
            }
            ObjectNode groupOutput = context.variablePool().objectNode();
            for (JsonNode selector : group.path("variables")) {
                DifySegment segment = context.variablePool().get(parts(selector));
                if (segment != null) {
                    groupOutput.set("output", segment.value().deepCopy());
                    break;
                }
            }
            outputs.set(groupName, groupOutput);
        }
        return DifyNodeResult.success(outputs);
    }

    private static List<String> parts(JsonNode selector) {
        List<String> result = new ArrayList<>();
        if (selector.isArray()) {
            selector.forEach(item -> result.add(item.asText()));
        }
        return result;
    }
}
