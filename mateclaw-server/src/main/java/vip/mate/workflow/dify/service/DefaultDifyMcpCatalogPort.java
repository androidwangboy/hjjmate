package vip.mate.workflow.dify.service;

// 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：实现 Dify MCP 工具解析：providerName/providerId 匹配已启用连接名，失败时按工具名在工具缓存中反查；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vip.mate.tool.mcp.model.McpServerEntity;
import vip.mate.tool.mcp.service.McpServerService;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class DefaultDifyMcpCatalogPort implements DifyMcpCatalogPort {

    private final McpServerService mcpServerService;
    private final ObjectMapper objectMapper;

    @Override
    public Optional<ResolvedServer> resolve(String providerName, String providerId, String toolName) {
        List<McpServerEntity> servers = mcpServerService.listEnabled();
        if (servers == null || servers.isEmpty()) {
            return Optional.empty();
        }
        String nameKey = normalize(providerName);
        String idKey = normalize(providerId);
        // 优先按 provider 名称或标识精确匹配连接名（忽略大小写与空白）。
        for (McpServerEntity server : servers) {
            if (server.getId() == null) continue;
            String serverName = normalize(server.getName());
            if ((!nameKey.isEmpty() && nameKey.equals(serverName))
                    || (!idKey.isEmpty() && idKey.equals(serverName))) {
                return Optional.of(new ResolvedServer(server.getId(), server.getName()));
            }
        }
        // 名称变更时按工具名在最近一次成功的工具缓存中反查。
        String toolKey = normalize(toolName);
        if (!toolKey.isEmpty()) {
            for (McpServerEntity server : servers) {
                if (server.getId() == null || server.getToolsCacheJson() == null
                        || server.getToolsCacheJson().isBlank()) continue;
                try {
                    JsonNode cached = objectMapper.readTree(server.getToolsCacheJson());
                    if (cached == null || !cached.isArray()) continue;
                    for (JsonNode tool : cached) {
                        if (toolKey.equals(normalize(tool.path("name").asText("")))) {
                            return Optional.of(new ResolvedServer(server.getId(), server.getName()));
                        }
                    }
                } catch (Exception ignored) {
                    // 单个连接的缓存损坏不影响其它连接
                }
            }
        }
        return Optional.empty();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }
}
