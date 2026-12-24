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
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：引入事件回调，专家节点流式转发正文/思考/工具事件；代码来源：AI生成
import vip.mate.workflow.dify.stream.DifyNodeEventSink;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
// 修改人:祝奔；时间：2026-12-14T14:11:35.718Z；修改原因/内容：区分逐字增量与降级整段结果的聚合；代码来源：AI生成
import java.util.function.BiConsumer;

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

    // 修改人:祝奔；时间：2026-12-24T06:58:10.000Z；修改原因/内容：记录渲染后的用户提示词到节点入参快照，供运行详情展示；代码来源：AI生成
    @Override
    public JsonNode inputDetails(DifyNodeContext context) {
        String prompt = context.variablePool().renderTemplateMasked(
                context.nodeData().path("prompt").asText(""), false);
        if (prompt == null || prompt.isEmpty()) {
            return null;
        }
        ArrayNode messages = ObjectMapperHolder.MAPPER.createArrayNode();
        messages.addObject().put("role", "user").put("text", prompt);
        return messages;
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
        // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：把本次专家执行的独立 conversationId 随 session 事件带出，便于后续转为继续对话；代码来源：AI生成
        if (context.sink() != null && context.sink() != DifyNodeEventSink.NOOP) {
            context.sink().event(context.nodeId(), "session", Map.of("conversationId", conversationId));
        }
        DifyAgentPort.AgentReply reply;
        try {
            // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：流式运行时逐增量转发给 SSE，同步路径保留原有聚合调用；代码来源：AI生成
            if (context.sink() == null || context.sink() == DifyNodeEventSink.NOOP) {
                reply = agentPort.chat(agentId, prompt, conversationId, context.workspaceId());
            } else {
                StringBuilder liveText = new StringBuilder();
                StringBuilder liveThinking = new StringBuilder();
                StringBuilder fallbackText = new StringBuilder();
                StringBuilder fallbackThinking = new StringBuilder();
                Map<String, Object> usage = new LinkedHashMap<>();
                // 修改人:祝奔；时间：2026-12-14T14:11:35.718Z；修改原因/内容：订阅 agent 图内逐字增量，直接推给工作流 SSE，同时聚合终值；代码来源：AI生成
                BiConsumer<String, String> deltaSink = (eventName, delta) -> {
                    if ("content_delta".equals(eventName)) {
                        liveText.append(delta);
                        context.sink().contentDelta(context.nodeId(), delta);
                    } else if ("thinking_delta".equals(eventName)) {
                        liveThinking.append(delta);
                        context.sink().thinkingDelta(context.nodeId(), delta);
                    }
                };
                DifyAgentPort.AgentCallContext callContext = new DifyAgentPort.AgentCallContext(
                        context.workspaceId(), context.username(), null, context.baseUrl(), deltaSink);
                // 修改人:祝奔；时间：2026-12-15T01:19:59.000Z；修改原因/内容：专家流链接入停止信号，停止时立即取消上游订阅并解除 blockLast 阻塞；代码来源：AI生成
                agentPort.chatStream(agentId, prompt, conversationId, callContext)
                        .takeUntilOther(context.sink().stopSignal())
                        .doOnNext(delta -> {
                            if (delta.event()) {
                                if ("_usage_final".equals(delta.eventType()) && delta.eventData() != null) {
                                    copyUsage(delta.eventData(), "promptTokens", usage);
                                    copyUsage(delta.eventData(), "completionTokens", usage);
                                    copyUsage(delta.eventData(), "runtimeModelName", usage);
                                    copyUsage(delta.eventData(), "runtimeProviderId", usage);
                                }
                                context.sink().event(context.nodeId(), delta.eventType(), delta.eventData());
                                return;
                            }
                            // 不具备逐字广播能力的降级 agent：保留整段结果用于兜底
                            if (delta.content() != null) {
                                fallbackText.append(delta.content());
                            }
                            if (delta.thinking() != null) {
                                fallbackThinking.append(delta.thinking());
                            }
                        })
                        .blockLast(Duration.ofMinutes(10));
                boolean streamed = liveText.length() > 0 || liveThinking.length() > 0;
                String finalText = streamed ? liveText.toString() : fallbackText.toString();
                String finalThinking = streamed ? liveThinking.toString() : fallbackThinking.toString();
                // 修改人:祝奔；时间：2026-12-14T14:11:35.718Z；修改原因/内容：降级 agent 未逐字广播时补发一次整段正文，保证前端仍能看到结果；代码来源：AI生成
                if (!streamed) {
                    if (!finalText.isEmpty()) {
                        context.sink().contentDelta(context.nodeId(), finalText);
                    }
                    if (!finalThinking.isEmpty()) {
                        context.sink().thinkingDelta(context.nodeId(), finalThinking);
                    }
                }
                reply = new DifyAgentPort.AgentReply(finalText, finalThinking, usage);
            }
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
                log.warn("专家节点解析结构化json:{} 异常", text , e);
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

    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：从专家 _usage_final 事件中提取统计字段；代码来源：AI生成
    private static void copyUsage(Map<String, Object> source, String key, Map<String, Object> target) {
        Object value = source.get(key);
        if (value != null) {
            target.put(key, value);
        }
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
