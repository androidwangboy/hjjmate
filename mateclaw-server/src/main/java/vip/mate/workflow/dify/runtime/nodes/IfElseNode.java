package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步实现 if-else 分支节点（cases 与旧版 conditions 兼容）；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;

/** if-else 节点：按 case 顺序短路求值，未命中走 false handle。 */
public class IfElseNode implements DifyNode {

    @Override public String type() { return "if-else"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.BRANCH; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        JsonNode cases = context.nodeData().path("cases");
        String selected = "false";
        boolean matched = false;

        if (cases.isArray() && !cases.isEmpty()) {
            for (JsonNode caseNode : cases) {
                if (DifyConditionEvaluator.evaluateGroup(caseNode.path("conditions"),
                        caseNode.path("logical_operator").asText("and"), context.variablePool())) {
                    selected = caseNode.path("case_id").asText("true");
                    matched = true;
                    break;
                }
            }
        } else {
            matched = DifyConditionEvaluator.evaluateGroup(context.nodeData().path("conditions"),
                    context.nodeData().path("logical_operator").asText("and"), context.variablePool());
            if (matched) {
                selected = "true";
            }
        }

        ObjectNode outputs = context.variablePool().objectNode();
        outputs.put("result", matched);
        outputs.put("selected_case_id", selected);
        return DifyNodeResult.success(outputs, selected);
    }
}
