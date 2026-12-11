package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-11T01:46:41.226Z；修改原因/内容：实现 Dify 专家节点：渲染提示词、聚合流式回复输出 text/answer/thinking/usage/json，JSON 解析失败降级为 text 并记录诊断；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import vip.mate.workflow.dify.runtime.DifyAgentPort;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.ObjectMapperHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 专家节点：节点内聚合并返回终值，不向工作流暴露逐流增量。 */
@Slf4j
public class AgentNode implements DifyNode {
    private final DifyAgentPort agentPort;

    public AgentNode(DifyAgentPort agentPort) {
        this.agentPort = agentPort;
    }

    @Override
    public String type() {
        return "agent";
    }

    @Override
    public DifyNodeExecutionType executionType() {
        return DifyNodeExecutionType.EXECUTABLE;
    }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        if (agentPort == null) {
            return DifyNodeResult.failed("专家节点未配置调用端口", "InvalidAgentPort");
        }
        long agentId;
        try {
            agentId = Long.parseLong(context.nodeData().path("agent_id").asText("").trim());
        } catch (NumberFormatException e) {
            return DifyNodeResult.failed("专家节点缺少有效 agent_id", "InvalidAgentId");
        }
        if (agentId <= 0) {
            return DifyNodeResult.failed("专家节点缺少有效 agent_id", "InvalidAgentId");
        }

        List<String> missing = new ArrayList<>();
        String prompt = context.variablePool().renderTemplate(context.nodeData().path("prompt").asText(""), missing);
        if (!missing.isEmpty()) {
            return DifyNodeResult.failed("专家节点提示词引用变量不存在: " + String.join(", ", missing),
                    "MissingVariable");
        }

        String conversationId = "dify-agent-" + context.runId() + "-" + context.nodeId() + "-" + UUID.randomUUID();
        DifyAgentPort.AgentReply reply;
        try {
            reply = agentPort.chat(agentId, prompt, conversationId, context.workspaceId());
        } catch (Exception e) {
            return DifyNodeResult.failed("专家调用失败: " + e.getMessage(), "AgentInvocationFailed");
        }

        String text = reply.text() == null ? "" : reply.text();
        ObjectNode outputs = context.variablePool().objectNode();
        outputs.put("text", text);
        outputs.put("answer", text);
        outputs.put("thinking", reply.thinking() == null ? "" : reply.thinking());
        if (reply.usage() != null && !reply.usage().isEmpty()) {
            outputs.set("usage", ObjectMapperHolder.MAPPER.valueToTree(reply.usage()));
        }
        
        List<String> diagnostics = new ArrayList<>();
        if ("json".equalsIgnoreCase(context.nodeData().path("output_format").asText("text"))) {
            try {
                String jsonText = stripCodeFence(text);
                JsonNode parsed = ObjectMapperHolder.MAPPER.readTree(jsonText);
                if (parsed == null || (!parsed.isObject() && !parsed.isArray())) {
                    throw new IllegalArgumentException("解析结果不是 JSON 对象");
                }
                outputs.set("json", parsed);
            } catch (Exception e) {
                log.warn("专家节点解析结构化json:{} 异常", jsonText , e);
                diagnostics.add("JSON 解析失败，已降级为 text: " + e.getMessage());
            }
        }
        if (!diagnostics.isEmpty()) {
            ArrayNode array = context.variablePool().arrayNode();
            diagnostics.forEach(array::add);
            outputs.set("diagnostics", array);
        }
        return DifyNodeResult.success(outputs);
    }

    private static String stripCodeFence(String value) {
        String trimmed = value.trim();
        if (!trimmed.startsWith("```json")) {
            return trimmed;
        }
        int firstNewline = trimmed.indexOf('\n');
        int lastFence = trimmed.lastIndexOf("```");
        if (firstNewline > 0 && lastFence > firstNewline) {
            return trimmed.substring(firstNewline + 1, lastFence).trim().replaceAll("\n", "");
        }
        return trimmed;
    }
}
