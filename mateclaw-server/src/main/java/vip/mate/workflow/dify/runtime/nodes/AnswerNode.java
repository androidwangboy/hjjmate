package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步实现 advanced-chat answer 节点；代码来源：AI生成

import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;

/** answer 节点：渲染 Dify 原生模板，输出 answer 文本与文件数组。 */
public class AnswerNode implements DifyNode {

    @Override public String type() { return "answer"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.RESPONSE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        String template = context.nodeData().path("answer").asText("");
        ObjectNode outputs = context.variablePool().objectNode();
        outputs.put("answer", context.variablePool().renderTemplate(template));
        outputs.set("files", context.variablePool().arrayNode());
        return DifyNodeResult.success(outputs);
    }
}
