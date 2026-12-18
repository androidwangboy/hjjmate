package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：新增 MCP 工具调用端口，隔离 MCP SDK 与 Dify 节点，出参统一为 JSON 数组；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Map;

/**
 * Dify MCP 节点调用端口。生产实现基于 McpClientManager 发起 tools/call；
 * 单测可直接打桩，无需真实 MCP 连接。
 */
public interface DifyMcpPort {

    /** content 固定为 JSON 数组；error 表示 MCP 服务端返回 isError=true。 */
    record McpToolResult(JsonNode content, boolean error) {
    }

    /**
     * 调用指定连接的工具。workspaceId 由运行上下文透传，仅供审计；
     * MCP 连接为系统级配置，不按 workspace 过滤。
     */
    McpToolResult call(long serverId, String toolName, Map<String, Object> arguments, Long workspaceId);
}
