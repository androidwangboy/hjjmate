package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步实现 start 节点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:51:22.192Z；修改原因/内容：补齐 JsonNode 导入以修复编译错误；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;

/** start 节点：把系统/用户输入作为节点输出，并校验必填变量。 */
public class StartNode implements DifyNode {

    @Override public String type() { return "start"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        ObjectNode outputs = context.variablePool().objectNode();
        context.variablePool().getByPrefix("sys").forEach(outputs::set);

        for (JsonNode variable : context.nodeData().path("variables")) {
            String name = variable.path("variable").asText("");
            boolean required = variable.path("required").asBoolean(false);
            if (required && !outputs.has(name)) {
                return DifyNodeResult.failed("缺少必填输入: " + name, "ValidationError");
            }
        }
        return DifyNodeResult.success(outputs);
    }
}
