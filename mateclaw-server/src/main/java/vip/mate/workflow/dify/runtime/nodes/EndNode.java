package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步实现 end 节点；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.DifySegment;

import java.util.ArrayList;
import java.util.List;

/** end 节点：按 data.outputs 的 value_selector 收集最终输出。 */
public class EndNode implements DifyNode {

    @Override public String type() { return "end"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.RESPONSE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        ObjectNode outputs = context.variablePool().objectNode();
        for (JsonNode output : context.nodeData().path("outputs")) {
            String name = output.path("variable").asText("");
            JsonNode selector = output.path("value_selector");
            if (name.isBlank() || !selector.isArray()) {
                continue;
            }
            List<String> parts = new ArrayList<>();
            selector.forEach(item -> parts.add(item.asText()));
            DifySegment segment = context.variablePool().get(parts);
            outputs.set(name, segment == null ? context.variablePool().nullNode() : segment.value().deepCopy());
        }
        return DifyNodeResult.success(outputs);
    }
}
