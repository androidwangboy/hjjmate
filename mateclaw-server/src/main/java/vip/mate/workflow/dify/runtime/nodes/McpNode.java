package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：实现 Dify MCP 节点：按参数配置绑定上游变量或常量，调用 MCP 工具并输出固定 result JSON 数组；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import vip.mate.workflow.dify.runtime.DifyMcpPort;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.DifySegment;
import vip.mate.workflow.dify.runtime.ObjectMapperHolder;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** MCP 节点：单个已启用连接下的单个工具调用，出参固定为 result（JSON 数组）。 */
@Slf4j
public class McpNode implements DifyNode {

    private final DifyMcpPort mcpPort;

    public McpNode(DifyMcpPort mcpPort) {
        this.mcpPort = mcpPort;
    }

    @Override
    public String type() {
        return "mcp";
    }

    @Override
    public DifyNodeExecutionType executionType() {
        return DifyNodeExecutionType.EXECUTABLE;
    }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        if (mcpPort == null) {
            return DifyNodeResult.failed("MCP 节点未配置调用端口", "InvalidMcpPort");
        }
        long serverId;
        try {
            serverId = Long.parseLong(context.nodeData().path("server_id").asText("").trim());
        } catch (NumberFormatException e) {
            return DifyNodeResult.failed("MCP 节点缺少有效 server_id", "InvalidMcpServer");
        }
        if (serverId <= 0) {
            return DifyNodeResult.failed("MCP 节点缺少有效 server_id", "InvalidMcpServer");
        }
        String toolName = context.nodeData().path("tool_name").asText("").trim();
        if (toolName.isEmpty()) {
            return DifyNodeResult.failed("MCP 节点缺少 tool_name", "InvalidMcpTool");
        }

        Map<String, Object> arguments = new LinkedHashMap<>();
        List<String> missing = new ArrayList<>();
        JsonNode parameters = context.nodeData().path("tool_parameters");
        if (parameters.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> iterator = parameters.fields();
            while (iterator.hasNext()) {
                Map.Entry<String, JsonNode> entry = iterator.next();
                String key = entry.getKey();
                JsonNode config = entry.getValue();
                if (!config.isObject()) {
                    arguments.put(key, toJavaValue(config));
                    continue;
                }
                boolean variable = "variable".equals(config.path("value_type").asText(""))
                        || (!config.has("value_type") && config.has("value_selector"));
                if (variable) {
                    JsonNode selector = config.path("value_selector");
                    if (!selector.isArray() || selector.size() < 2) {
                        missing.add(key);
                        continue;
                    }
                    List<String> parts = new ArrayList<>();
                    selector.forEach((part) -> parts.add(part.asText()));
                    DifySegment segment = context.variablePool().get(parts);
                    if (segment == null || segment.value() == null || segment.value().isNull()) {
                        missing.add(key);
                        continue;
                    }
                    arguments.put(key, toJavaValue(segment.value()));
                } else {
                    JsonNode value = config.get("value");
                    if (value != null && !value.isNull()) {
                        arguments.put(key, toJavaValue(value));
                    }
                }
            }
        }
        if (!missing.isEmpty()) {
            return DifyNodeResult.failed("MCP 工具参数引用变量不存在: " + String.join(", ", missing),
                    "MissingVariable");
        }

        DifyMcpPort.McpToolResult reply;
        try {
            reply = mcpPort.call(serverId, toolName, arguments, context.workspaceId());
        } catch (Exception e) {
            log.error("MCP 节点调用失败", e);
            return DifyNodeResult.failed("MCP 工具调用失败: " + e.getMessage(), "McpToolError");
        }
        if (reply == null) {
            return DifyNodeResult.failed("MCP 工具未返回结果", "McpToolError");
        }
        if (reply.error()) {
            return DifyNodeResult.failed("MCP 工具返回错误: " + summarize(reply.content()), "McpToolError");
        }

        ObjectNode outputs = context.variablePool().objectNode();
        ArrayNode result = reply.content() != null && reply.content().isArray()
                ? (ArrayNode) reply.content()
                : context.variablePool().arrayNode();
        outputs.set("result", result);
        return DifyNodeResult.success(outputs);
    }

    /** JsonNode 转 MCP 参数所需的 Java 值，结构化节点递归转 Map/List。 */
    private static Object toJavaValue(JsonNode node) {
        if (node == null || node.isNull()) return null;
        if (node.isTextual()) return node.asText();
        if (node.isBoolean()) return node.asBoolean();
        if (node.isIntegralNumber()) return node.asLong();
        if (node.isFloatingPointNumber()) return node.asDouble();
        return ObjectMapperHolder.MAPPER.convertValue(node, Object.class);
    }

    private static String summarize(JsonNode content) {
        if (content == null || !content.isArray() || content.isEmpty()) return "";
        StringBuilder builder = new StringBuilder();
        for (JsonNode item : content) {
            String text = item.isTextual() ? item.asText()
                    : (item.has("text") ? item.path("text").asText() : item.toString());
            if (builder.length() > 0) builder.append(" ");
            builder.append(text);
            if (builder.length() > 300) {
                builder.setLength(300);
                break;
            }
        }
        return builder.toString();
    }
}
