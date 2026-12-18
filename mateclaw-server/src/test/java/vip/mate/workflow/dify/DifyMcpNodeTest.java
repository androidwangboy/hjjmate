package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：新增 MCP 节点测试，覆盖变量绑定、常量入参、JSON 数组出参、缺失变量与调用失败；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vip.mate.workflow.dify.runtime.*;
import vip.mate.workflow.dify.runtime.nodes.DifyNodeRegistries;
import vip.mate.workflow.dify.service.DifyModelMappingPort;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class DifyMcpNodeTest {

    private ObjectMapper objectMapper;
    private DifyVariablePool pool;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        pool = new DifyVariablePool(objectMapper);
        pool.add("start-1.query", "select 1");
    }

    @Test
    void bindsVariableArgumentAndExpandsJsonArrayResult() throws Exception {
        AtomicReference<Map<String, Object>> seen = new AtomicReference<>();
        DifyRunResult result = run(variableGraph(), (serverId, toolName, args, ws) -> {
            seen.set(args);
            return new DifyMcpPort.McpToolResult(json("[{\"id\":1}]"), false);
        });

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals("select 1", seen.get().get("sql"));
        JsonNode output = result.outputs().path("output");
        assertTrue(output.isArray());
        assertEquals(1, output.get(0).path("id").asInt());
    }

    @Test
    void supportsConstantArgument() throws Exception {
        AtomicReference<Map<String, Object>> seen = new AtomicReference<>();
        DifyRunResult result = run(constantGraph(), (serverId, toolName, args, ws) -> {
            seen.set(args);
            return new DifyMcpPort.McpToolResult(json("[{\"ok\":true}]"), false);
        });

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals("select 2", seen.get().get("sql"));
        assertTrue(result.outputs().path("output").get(0).path("ok").asBoolean());
    }

    @Test
    void missingVariableFailsWithoutCallingTool() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        DifyRunResult result = run(missingGraph(), (serverId, toolName, args, ws) -> {
            calls.incrementAndGet();
            return new DifyMcpPort.McpToolResult(objectMapper.createArrayNode(), false);
        });

        assertFalse(result.succeeded());
        assertTrue(result.errorMessage().contains("引用变量不存在"), result.errorMessage());
        assertEquals(0, calls.get());
    }

    @Test
    void toolErrorAndExceptionAreReported() throws Exception {
        DifyRunResult toolError = run(constantGraph(), (serverId, toolName, args, ws) ->
                new DifyMcpPort.McpToolResult(json("[{\"text\":\"boom\"}]"), true));
        assertFalse(toolError.succeeded());
        assertTrue(toolError.errorMessage().contains("boom"));

        DifyRunResult exception = run(constantGraph(), (serverId, toolName, args, ws) -> {
            throw new IllegalStateException("offline");
        });
        assertFalse(exception.succeeded());
        assertTrue(exception.errorMessage().contains("offline"));
    }

    private DifyRunResult run(JsonNode graph, DifyMcpPort mcpPort) {
        DifyNodeRegistry registry = DifyNodeRegistries.full(
                (providerId, modelId, messages, params) -> "ok",
                (DifyModelMappingPort) (workspaceId, provider, model) -> Optional.empty(),
                request -> new DifyHttpPort.Response(200, "{}", Map.of()),
                (language, code, inputs, timeout) -> objectMapper.createObjectNode(),
                (agentId, prompt, conversationId, workspaceId) ->
                        new DifyAgentPort.AgentReply("ok", "", Map.of()),
                request -> new DifyKnowledgeRetrievalPort.RetrievalResult(java.util.List.of()),
                mcpPort);
        return new DifyGraphEngine(graph, registry, pool, objectMapper,
                new DifyGraphConfig(4, 0L, 1000), 1L, null, 42L).run();
    }

    private JsonNode json(String text) {
        try {
            return objectMapper.readTree(text);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private JsonNode variableGraph() throws Exception {
        return graph("""
                {"value_type":"variable","value_selector":["start-1","query"]}
                """);
    }

    private JsonNode missingGraph() throws Exception {
        return graph("""
                {"value_type":"variable","value_selector":["missing-node","query"]}
                """);
    }

    private JsonNode constantGraph() throws Exception {
        return graph("""
                {"value_type":"constant","value":"select 2"}
                """);
    }

    private JsonNode graph(String parameter) throws Exception {
        String json = """
                {
                  "nodes": [
                    {"id":"start-1","data":{"type":"start","title":"Start","variables":[]}},
                    {"id":"mcp-1","data":{"type":"mcp","title":"MCP","server_id":"12",
                      "tool_name":"query","tool_parameters":{"sql":%s}}},
                    {"id":"end-1","data":{"type":"end","title":"End",
                      "outputs":[{"variable":"output","value_selector":["mcp-1","result"]}]}}
                  ],
                  "edges": [
                    {"id":"e1","source":"start-1","target":"mcp-1","sourceHandle":"source","targetHandle":"target"},
                    {"id":"e2","source":"mcp-1","target":"end-1","sourceHandle":"source","targetHandle":"target"}
                  ]
                }
                """;
        return objectMapper.readTree(String.format(json, parameter));
    }
}
