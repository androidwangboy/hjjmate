package vip.mate.workflow.dify.service;

// 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：定义 Dify MCP 工具解析器端口，供 DSL 导入器把 tool 节点转译为本系统 mcp 节点；代码来源：AI生成

import java.util.Optional;

/** 把 Dify DSL 中 MCP 类型 tool 节点的 provider/tool 解析为本系统已启用的 MCP 连接。 */
public interface DifyMcpCatalogPort {

    /**
     * 解析 MCP 连接：优先按 providerName / providerId 匹配连接名，其次按 toolName 在连接工具缓存中反查。
     * 返回空表示当前工作区没有可用连接，由调用方给出 WARNING 并在编辑器中补选。
     */
    Optional<ResolvedServer> resolve(String providerName, String providerId, String toolName);

    record ResolvedServer(Long serverId, String serverName) {
    }
}
