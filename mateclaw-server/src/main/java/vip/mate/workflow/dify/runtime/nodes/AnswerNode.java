package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步实现 advanced-chat answer 节点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：answer 节点在流式运行时把渲染后的回复作为 content_delta 发出；代码来源：AI生成

import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.stream.DifyNodeEventSink;

/** answer 节点：渲染 Dify 原生模板，输出 answer 文本与文件数组。 */
public class AnswerNode implements DifyNode {

    @Override public String type() { return "answer"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.RESPONSE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        String template = context.nodeData().path("answer").asText("");
        String answer = context.variablePool().renderTemplate(template);
        // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：流式运行下把最终可见回复推送给前端；代码来源：AI生成
        if (context.sink() != null && context.sink() != DifyNodeEventSink.NOOP && !answer.isEmpty()) {
            context.sink().contentDelta(context.nodeId(), answer);
        }
        ObjectNode outputs = context.variablePool().objectNode();
        outputs.put("answer", answer);
        outputs.set("files", context.variablePool().arrayNode());
        return DifyNodeResult.success(outputs);
    }
}
