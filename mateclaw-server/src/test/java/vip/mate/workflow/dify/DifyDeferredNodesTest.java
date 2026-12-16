package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-09T03:17:54.448Z；修改原因/内容：第8步验证 tool/knowledge-retrieval 导入显式报错且未注册节点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T01:47:54.457Z；修改原因/内容：专家节点已在运行时注册，更新断言并补齐端口参数；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：知识检索节点已支持，更新导入与注册断言；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：mcp 节点已支持，更新导入白名单与注册断言；代码来源：AI生成

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vip.mate.workflow.dify.dto.DifyImportDiagnostic;
import vip.mate.workflow.dify.dto.DifyImportResult;
import vip.mate.workflow.dify.parser.DifyDslImporter;
import vip.mate.workflow.dify.parser.DifyDslParser;
import vip.mate.workflow.dify.runtime.*;
import vip.mate.workflow.dify.runtime.nodes.DifyNodeRegistries;
import vip.mate.workflow.dify.service.DifyModelMappingPort;
// 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：导入器新增 MCP 目录端口依赖，测试补空实现保持普通 tool 延期语义；代码来源：AI生成
import vip.mate.workflow.dify.service.DifyMcpCatalogPort;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 第 8 步交付物验证：延期节点在导入期显式报错，且引擎注册表不提供实现。 */
class DifyDeferredNodesTest {

    private ObjectMapper objectMapper;
    private DifyDslImporter importer;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        DifyModelMappingPort mappingPort = (workspaceId, provider, model) ->
                Optional.of(new DifyModelMappingPort.ResolvedModel(provider, 1L));
        // 普通 tool 节点不带 provider_type=mcp，空解析端口不影响其延期诊断语义。
        DifyMcpCatalogPort mcpPort = (providerName, providerId, toolName) -> Optional.empty();
        importer = new DifyDslImporter(new DifyDslParser(objectMapper), mappingPort, mcpPort, objectMapper);
    }

    @Test
    void toolNodeIsRejectedWithExplicitDiagnostic() {
        DifyImportResult result = importer.importDsl(dsl("tool"), 1L);
        assertTrue(result.errors().stream().anyMatch(d ->
                "tool".equals(d.nodeType()) && DifyImportDiagnostic.UNSUPPORTED_NODE.equals(d.code())));
    }

    @Test
    void knowledgeRetrievalNodeIsAccepted() {
        DifyImportResult result = importer.importDsl(dsl("knowledge-retrieval"), 1L);
        assertTrue(result.errors().stream().noneMatch(d ->
                "knowledge-retrieval".equals(d.nodeType())
                        && DifyImportDiagnostic.UNSUPPORTED_NODE.equals(d.code())));
    }

    @Test
    void mcpNodeIsAccepted() {
        DifyImportResult result = importer.importDsl(dsl("mcp"), 1L);
        assertTrue(result.errors().stream().noneMatch(d ->
                "mcp".equals(d.nodeType()) && DifyImportDiagnostic.UNSUPPORTED_NODE.equals(d.code())));
    }

    @Test
    void deferredNodesAreNotRegisteredInEngine() {
        DifyNodeRegistry registry = DifyNodeRegistries.full(
                (providerId, modelId, messages, params) -> "ok",
                (workspaceId, provider, model) -> Optional.empty(),
                request -> new DifyHttpPort.Response(200, "{}", Map.of()),
                (language, code, inputs, timeout) -> objectMapper.createObjectNode(),
                (agentId, prompt, conversationId, workspaceId) ->
                        new DifyAgentPort.AgentReply("ok", "", Map.of()),
                request -> new DifyKnowledgeRetrievalPort.RetrievalResult(java.util.List.of()));

        assertFalse(registry.supports("tool"));
        assertTrue(registry.supports("knowledge-retrieval"));
        assertTrue(registry.supports("agent"));
        assertTrue(registry.supports("mcp"));
        assertFalse(registry.supports("loop"));
    }

    private static String dsl(String nodeType) {
        return """
                version: 0.6.0
                kind: app
                app:
                  name: deferred-node-test
                  mode: workflow
                workflow:
                  conversation_variables: []
                  environment_variables: []
                  features: {}
                  graph:
                    nodes:
                      - id: start-1
                        data: {type: start, title: Start}
                      - id: deferred-1
                        data: {type: %s, title: Deferred}
                      - id: end-1
                        data: {type: end, title: End}
                    edges:
                      - {id: e1, source: start-1, target: deferred-1, sourceHandle: source, targetHandle: target}
                      - {id: e2, source: deferred-1, target: end-1, sourceHandle: source, targetHandle: target}
                """.formatted(nodeType);
    }
}
