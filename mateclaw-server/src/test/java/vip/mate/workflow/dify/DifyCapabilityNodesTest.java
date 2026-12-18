package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-09T03:02:29.431Z；修改原因/内容：第7步增加 LLM/HTTP/Code 能力节点测试；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:02:55.524Z；修改原因/内容：结构化输出测试补齐开关与 schema 字段；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:08:03.333Z；修改原因/内容：修正测试替身中的受检异常编译错误；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T01:47:54.457Z；修改原因/内容：注册表增加专家节点端口参数并提供测试桩；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：能力节点测试补齐知识检索端口参数与节点类型；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vip.mate.skill.runtime.SkillScriptExecutionService;
import vip.mate.workflow.dify.runtime.*;
import vip.mate.workflow.dify.runtime.nodes.*;
import vip.mate.workflow.dify.service.DifyModelMappingPort;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** 第 7 步交付物验证：LLM 类节点、HTTP 节点、Code wrapper 与输出校验、SSRF 防护。 */
class DifyCapabilityNodesTest {

    private ObjectMapper objectMapper;
    private DifyVariablePool pool;
    private String llmAnswer;
    private boolean mappingAvailable;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        pool = new DifyVariablePool(objectMapper);
        llmAnswer = "ok";
        mappingAvailable = true;
    }

    @Test
    void llmNodeParsesStructuredOutput() throws Exception {
        llmAnswer = "{\"summary\":\"done\",\"score\":9}";
        DifyNode node = new LlmNode(llmPort(), mappingPort());
        DifyNodeResult result = run(node, """
                {"model":{"provider":"openai","name":"gpt-4","completion_params":{"temperature":0}},
                 "prompt_template":[{"role":"user","text":"Summarize {{#sys.query#}}"}],
                 "structured_output_enabled":true,
                 "structured_output":{"summary":{"type":"string"},"score":{"type":"number"}}}
                """);
        assertEquals(DifyNodeResult.Status.SUCCEEDED, result.status());
        assertEquals("done", result.outputs().path("summary").asText());
        assertEquals(9, result.outputs().path("score").asInt());
    }

    @Test
    void llmNodeFailsWithoutModelMapping() throws Exception {
        mappingAvailable = false;
        DifyNodeResult result = run(new LlmNode(llmPort(), mappingPort()),
                "{\"model\":{\"provider\":\"openai\",\"name\":\"gpt-4\"},"
                        + "\"prompt_template\":[{\"role\":\"user\",\"text\":\"hi\"}]}");
        assertEquals(DifyNodeResult.Status.FAILED, result.status());
        assertTrue(result.errorMessage().contains("模型未映射"));
    }

    @Test
    void questionClassifierSelectsClassHandle() throws Exception {
        llmAnswer = "greeting";
        DifyNodeResult result = run(new QuestionClassifierNode(llmPort(), mappingPort()), """
                {"model":{"provider":"openai","name":"gpt-4"},
                 "query_variable_selector":["sys","query"],
                 "classes":[{"id":"cls_greeting","name":"greeting"},{"id":"cls_other","name":"other"}]}
                """);
        assertEquals("cls_greeting", result.selectedHandle());
        assertEquals("greeting", result.outputs().path("category_name").asText());
    }

    @Test
    void parameterExtractorValidatesExtractedParameters() throws Exception {
        llmAnswer = "{\"city\":\"Shenzhen\",\"count\":3}";
        DifyNodeResult result = run(new ParameterExtractorNode(llmPort(), mappingPort()), """
                {"model":{"provider":"openai","name":"gpt-4"},
                 "query":["sys","query"],
                 "parameters":[
                   {"name":"city","type":"string","description":"city name","required":true},
                   {"name":"count","type":"number","description":"count","required":true}
                 ]}
                """);
        assertEquals(1, result.outputs().path("__is_success").asInt());
        assertEquals("Shenzhen", result.outputs().path("city").asText());
        assertEquals(3, result.outputs().path("count").asInt());
    }

    @Test
    void httpRequestBuildsRequestAndExposesJson() throws Exception {
        AtomicReference<DifyHttpPort.Request> captured = new AtomicReference<>();
        DifyHttpPort port = request -> {
            captured.set(request);
            return new DifyHttpPort.Response(200, "{\"ok\":true}", Map.of("content-type", "application/json"));
        };
        DifyNodeResult result = run(new HttpRequestNode(port), """
                {"method":"POST","url":"https://example.com/api?old=1",
                 "headers":"{\\"X-Token\\": \\"{{#sys.query#}}\\"}",
                 "params":"{\\"q\\": \\"hello\\"}",
                 "body":{"type":"json","data":[{"key":"","value":"{\\"a\\":1}"}]},
                 "authorization":{"type":"api-key","config":{"type":"bearer","api_key":"secret"}}}
                """);
        assertEquals(DifyNodeResult.Status.SUCCEEDED, result.status());
        assertTrue(captured.get().url().contains("q=hello"));
        assertEquals("Bearer secret", captured.get().headers().get("Authorization"));
        assertTrue(result.outputs().path("json").path("ok").asBoolean());
    }

    @Test
    void httpRequestReportsPortFailure() throws Exception {
        DifyHttpPort port = request -> { throw new IllegalStateException("network down"); };
        DifyNodeResult result = run(new HttpRequestNode(port),
                "{\"method\":\"GET\",\"url\":\"https://example.com\"}");
        assertEquals(DifyNodeResult.Status.FAILED, result.status());
    }

    @Test
    void codeNodeValidatesOutputSchema() throws Exception {
        DifyCodeExecutorPort executor = (language, code, inputs, timeout) -> {
            try {
                return objectMapper.readTree("{\"result\":\"ok\"}");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        };
        DifyNode node = new CodeNode(executor);
        DifyNodeResult ok = run(node, """
                {"code_language":"python3","code":"def main(): return {'result':'ok'}",
                 "outputs":{"result":{"type":"string","children":null}},"variables":[]}
                """);
        assertEquals(DifyNodeResult.Status.SUCCEEDED, ok.status());

        DifyNodeResult bad = run(node, """
                {"code_language":"python3","code":"def main(): return {'result':'ok'}",
                 "outputs":{"count":{"type":"number","children":null}},"variables":[]}
                """);
        assertEquals(DifyNodeResult.Status.FAILED, bad.status());
    }

    @Test
    void defaultCodeExecutorRunsPythonWrapper() throws Exception {
        DefaultDifyCodeExecutorPort executor = new DefaultDifyCodeExecutorPort(
                new SkillScriptExecutionService(), objectMapper);
        JsonNode inputs = objectMapper.readTree("{\"x\":21}");
        JsonNode result = executor.execute("python3", "def main(x):\n    return {'doubled': x * 2}\n", inputs, 30);
        assertEquals(42, result.path("doubled").asInt());
    }

    @Test
    void defaultHttpPortBlocksPrivateAddresses() {
        DefaultDifyHttpPort port = new DefaultDifyHttpPort();
        assertThrows(IllegalArgumentException.class, () -> port.execute(
                new DifyHttpPort.Request("GET", "http://127.0.0.1:8080", Map.of(), "", 1000, 1000, 1024)));
    }

    @Test
    void codeOutputValidatorRejectsMissingKey() throws Exception {
        JsonNode schema = objectMapper.readTree("{\"value\":{\"type\":\"string\"}}");
        JsonNode result = objectMapper.readTree("{\"other\":\"x\"}");
        assertThrows(IllegalArgumentException.class, () -> DifyCodeOutputValidator.validate(result, schema));
    }

    @Test
    void fullRegistryCoversCapabilityNodes() {
        DifyNodeRegistry registry = DifyNodeRegistries.full(llmPort(), mappingPort(),
                request -> new DifyHttpPort.Response(200, "{}", Map.of()),
                (language, code, inputs, timeout) -> objectMapper.createObjectNode(),
                (agentId, prompt, conversationId, workspaceId) ->
                        new DifyAgentPort.AgentReply("ok", "", Map.of()),
                request -> new DifyKnowledgeRetrievalPort.RetrievalResult(List.of()));
        for (String type : List.of("llm", "question-classifier", "parameter-extractor",
                "http-request", "code", "agent", "knowledge-retrieval")) {
            assertTrue(registry.supports(type), "缺少能力节点: " + type);
        }
    }

    private DifyLlmPort llmPort() {
        return (providerId, modelId, messages, params) -> llmAnswer;
    }

    private DifyModelMappingPort mappingPort() {
        return (workspaceId, provider, model) -> mappingAvailable
                ? Optional.of(new DifyModelMappingPort.ResolvedModel(provider, 1L))
                : Optional.empty();
    }

    private DifyNodeResult run(DifyNode node, String dataJson) throws Exception {
        JsonNode data = objectMapper.readTree(dataJson);
        return node.execute(new DifyNodeContext("n1", node.type(), data, pool, 1L, null, null, 42L));
    }
}
