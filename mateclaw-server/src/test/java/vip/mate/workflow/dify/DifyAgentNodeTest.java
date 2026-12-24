package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-11T01:53:07.182Z；修改原因/内容：新增专家节点测试，覆盖流式聚合出参、JSON 解析成功与失败降级、提示词变量与 agent_id 校验；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T01:53:44.390Z；修改原因/内容：断言改为校验引擎返回的错误消息而非 errorType；代码来源：AI生成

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

class DifyAgentNodeTest {

    private ObjectMapper objectMapper;
    private DifyVariablePool pool;

    @BeforeEach
    void setUp() throws Exception {
        objectMapper = new ObjectMapper();
        pool = new DifyVariablePool(objectMapper);
        pool.add("source.query", "问题");
    }

    @Test
    void aggregatesReplyAndWritesCanonicalOutputs() throws Exception {
        DifyAgentPort.AgentReply reply = new DifyAgentPort.AgentReply("最终答案", "思考中",
                Map.of("promptTokens", 3, "completionTokens", 5));
        DifyRunResult result = run(graph("12", "请处理 {{#source.query#}}", "text"), (id, prompt, conv, ws) -> reply);

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals("最终答案", result.outputs().path("output").asText());
        JsonNode outputs = agentOutputs(result);
        assertEquals("最终答案", outputs.path("text").asText());
        assertEquals("最终答案", outputs.path("answer").asText());
        assertEquals("思考中", outputs.path("thinking").asText());
        assertEquals(3, outputs.path("usage").path("promptTokens").asInt());
    }

    @Test
    void rendersPromptBeforeCallingExpert() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        DifyAgentPort port = (id, prompt, conv, ws) -> {
            seen.set(prompt);
            return new DifyAgentPort.AgentReply("ok", "", Map.of());
        };

        assertTrue(run(graph("12", "请处理 {{#source.query#}}", "text"), port).succeeded());
        assertEquals("请处理 问题", seen.get());
    }

    @Test
    void jsonOutputParsesFencedObject() throws Exception {
        DifyAgentPort.AgentReply reply = new DifyAgentPort.AgentReply("```json\n{\"ok\":true}\n```", "", Map.of());
        DifyRunResult result = run(graph("12", "hello", "json"), (id, prompt, conv, ws) -> reply);

        assertTrue(result.succeeded(), result.errorMessage());
        JsonNode outputs = agentOutputs(result);
        assertTrue(outputs.path("json").path("ok").asBoolean());
        assertTrue(outputs.path("diagnostics").isEmpty());
    }

    @Test
    void jsonParseFailureDegradesToTextWithDiagnostic() throws Exception {
        DifyAgentPort.AgentReply reply = new DifyAgentPort.AgentReply("不是 JSON", "", Map.of());
        DifyRunResult result = run(graph("12", "hello", "json"), (id, prompt, conv, ws) -> reply);

        assertTrue(result.succeeded(), result.errorMessage());
        JsonNode outputs = agentOutputs(result);
        assertEquals("不是 JSON", outputs.path("text").asText());
        assertTrue(outputs.path("json").isMissingNode());
        assertEquals(1, outputs.path("diagnostics").size());
        assertTrue(outputs.path("diagnostics").get(0).asText().startsWith("JSON 解析失败"));
    }

    @Test
    void missingPromptVariableFailsWithoutCallingExpert() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        DifyAgentPort port = (id, prompt, conv, ws) -> {
            calls.incrementAndGet();
            return new DifyAgentPort.AgentReply("ok", "", Map.of());
        };
        DifyRunResult result = run(graph("12", "{{#missing.var#}}", "text"), port);

        assertFalse(result.succeeded());
        assertTrue(result.errorMessage().contains("提示词引用变量不存在"));
        assertEquals(0, calls.get());
    }

    // 修改人:祝奔；时间：2026-12-24T06:58:10.000Z；修改原因/内容：校验专家节点入参详情记录渲染后的用户提示词并遮蔽 secret；代码来源：AI生成
    @Test
    void inputDetailsRecordsRenderedUserPromptAndMasksSecrets() throws Exception {
        pool = DifyVariablePool.fromGraph(objectMapper.readTree("""
                {"workflow":{"environment_variables":[{"name":"API_KEY","value":"top-secret","secret":true}]}}
                """), Map.of(), objectMapper);
        pool.add("source.query", "问题");
        DifyRunResult result = run(graph("12", "请处理 {{#source.query#}}，密钥 {{#env.API_KEY#}}", "text"),
                (id, prompt, conv, ws) -> new DifyAgentPort.AgentReply("ok", "", Map.of()));

        assertTrue(result.succeeded(), result.errorMessage());
        JsonNode prompts = result.nodeExecutions().stream()
                .filter(record -> "agent-1".equals(record.nodeId()))
                .findFirst().orElseThrow().inputs().path("prompt_messages");
        assertEquals(1, prompts.size());
        assertEquals("user", prompts.get(0).path("role").asText());
        assertEquals("请处理 问题，密钥 ***", prompts.get(0).path("text").asText());
    }

    @Test
    void missingAgentIdFailsWithoutCallingExpert() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        DifyAgentPort port = (id, prompt, conv, ws) -> {
            calls.incrementAndGet();
            return new DifyAgentPort.AgentReply("ok", "", Map.of());
        };
        DifyRunResult result = run(graph("", "hello", "text"), port);

        assertFalse(result.succeeded());
        assertTrue(result.errorMessage().contains("agent_id"));
        assertEquals(0, calls.get());
    }

    private DifyRunResult run(JsonNode graph, DifyAgentPort port) {
        DifyNodeRegistry registry = DifyNodeRegistries.full(
                (providerId, modelId, messages, params) -> "ok",
                (DifyModelMappingPort) (workspaceId, provider, model) -> Optional.empty(),
                request -> new DifyHttpPort.Response(200, "{}", Map.of()),
                (language, code, inputs, timeout) -> objectMapper.createObjectNode(),
                port,
                request -> new DifyKnowledgeRetrievalPort.RetrievalResult(java.util.List.of()));
        return new DifyGraphEngine(graph, registry, pool, objectMapper,
                new DifyGraphConfig(4, 0L, 1000), 1L, null, 42L).run();
    }

    private JsonNode agentOutputs(DifyRunResult result) {
        return result.nodeExecutions().stream()
                .filter(record -> "agent-1".equals(record.nodeId()))
                .findFirst()
                .orElseThrow()
                .outputs();
    }

    private JsonNode graph(String agentId, String prompt, String format) throws Exception {
        String json = """
                {
                  "nodes": [
                    {"id":"start-1","data":{"type":"start","title":"Start"}},
                    {"id":"agent-1","data":{"type":"agent","title":"Expert",
                      "agent_id":"%s","prompt":"%s","output_format":"%s"}},
                    {"id":"end-1","data":{"type":"end","title":"End",
                      "outputs":[{"variable":"output","value_selector":["agent-1","text"]}]}}
                  ],
                  "edges": [
                    {"id":"e1","source":"start-1","target":"agent-1","sourceHandle":"source","targetHandle":"target"},
                    {"id":"e2","source":"agent-1","target":"end-1","sourceHandle":"source","targetHandle":"target"}
                  ]
                }
                """;
        return objectMapper.readTree(String.format(json, agentId, prompt, format));
    }
}
