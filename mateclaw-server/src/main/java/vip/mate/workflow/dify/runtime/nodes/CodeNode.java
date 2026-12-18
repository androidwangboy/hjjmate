package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步实现 code 节点：wrapper 入参注入 + 输出 schema 校验；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:01:39.734Z；修改原因/内容：避免非对象返回值强转失败，统一包装为输出对象；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import vip.mate.workflow.dify.runtime.DifyCodeExecutorPort;
import vip.mate.workflow.dify.runtime.DifyCodeOutputValidator;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;

import java.util.ArrayList;
import java.util.List;

/** code 节点：按 value_selector 注入入参，执行用户 main 函数并校验输出 schema。 */
@Slf4j
public class CodeNode implements DifyNode {

    private final DifyCodeExecutorPort executorPort;

    public CodeNode(DifyCodeExecutorPort executorPort) {
        this.executorPort = executorPort;
    }

    @Override public String type() { return "code"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        ObjectNode inputs = context.variablePool().objectNode();
        for (JsonNode variable : context.nodeData().path("variables")) {
            String name = variable.path("name").asText(variable.path("variable").asText(""));
            JsonNode selector = variable.path("value_selector");
            if (name.isBlank() || !selector.isArray()) {
                continue;
            }
            List<String> parts = new ArrayList<>();
            selector.forEach(item -> parts.add(item.asText()));
            var segment = context.variablePool().get(parts);
            inputs.set(name, segment == null ? context.variablePool().nullNode() : segment.value().deepCopy());
        }

        JsonNode result;
        try {
            result = executorPort.execute(
                    context.nodeData().path("code_language").asText("python3"),
                    context.nodeData().path("code").asText(""),
                    inputs,
                    context.nodeData().path("timeout").asLong(30));
        } catch (Exception e) {
            return DifyNodeResult.failed("Code 执行失败: " + e.getMessage(), "CodeExecutionError");
        }

        try {
            DifyCodeOutputValidator.validate(result, context.nodeData().path("outputs"));
        } catch (Exception e) {
            log.error("Code 节点调用失败", e);
            return DifyNodeResult.failed("Code 输出校验失败: " + e.getMessage(), "OutputValidationError");
        }
        ObjectNode outputs = context.variablePool().objectNode();
        if (result != null && result.isObject()) {
            result.fields().forEachRemaining(entry -> outputs.set(entry.getKey(), entry.getValue()));
        } else if (result != null) {
            outputs.set("result", result);
        }
        return DifyNodeResult.success(outputs);
    }
}
