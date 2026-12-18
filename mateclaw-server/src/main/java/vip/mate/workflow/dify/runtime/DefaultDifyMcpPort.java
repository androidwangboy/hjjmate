package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：实现 MCP 调用端口，使用活动客户端发起 tools/call 并将 content 归一化为固定 JSON 数组；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import vip.mate.tool.mcp.runtime.McpClientManager;

import java.util.Map;

/** MCP 工具调用的生产实现：复用系统级已连接的 McpSyncClient，不新建连接。 */
@Slf4j
@Component
public class DefaultDifyMcpPort implements DifyMcpPort {

    private final McpClientManager mcpClientManager;
    private final ObjectMapper objectMapper;

    public DefaultDifyMcpPort(McpClientManager mcpClientManager, ObjectMapper objectMapper) {
        this.mcpClientManager = mcpClientManager;
        this.objectMapper = objectMapper;
    }

    @Override
    public McpToolResult call(long serverId, String toolName, Map<String, Object> arguments, Long workspaceId) {
        McpSyncClient client = mcpClientManager.getActiveClients().get(serverId);
        if (client == null) {
            throw new IllegalStateException("MCP 连接未激活或未启用: " + serverId);
        }
        McpSchema.CallToolRequest request = McpSchema.CallToolRequest.builder()
                .name(toolName)
                .arguments(arguments == null ? Map.of() : arguments)
                .build();
        McpSchema.CallToolResult result = client.callTool(request);
        return new McpToolResult(toArray(result), result != null && Boolean.TRUE.equals(result.isError()));
    }

    /** 将 tools/call 的 content 归一为 JSON 数组：JSON 文本展开为元素，其余包装为对象元素。 */
    private ArrayNode toArray(McpSchema.CallToolResult result) {
        ArrayNode array = objectMapper.createArrayNode();
        if (result == null || result.content() == null) {
            return array;
        }
        for (var content : result.content()) {
            if (content instanceof McpSchema.TextContent textContent) {
                appendJsonOrText(array, textContent.text());
            } else {
                ObjectNode row = objectMapper.createObjectNode();
                row.put("type", content.getClass().getSimpleName().replace("Content", "").toLowerCase());
                row.put("raw", content.toString());
                array.add(row);
            }
        }
        return array;
    }

    private void appendJsonOrText(ArrayNode target, String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        try {
            JsonNode parsed = objectMapper.readTree(text);
            if (parsed != null && parsed.isArray()) {
                parsed.forEach(target::add);
                return;
            }
            if (parsed != null && parsed.isObject()) {
                target.add(parsed);
                return;
            }
        } catch (Exception ignored) {
            // 非 JSON 文本按普通文本包装，不阻断执行
        }
        ObjectNode row = objectMapper.createObjectNode();
        row.put("type", "text");
        row.put("text", text);
        target.add(row);
    }
}
