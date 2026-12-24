package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-09T02:37:29.073Z；修改原因/内容：第5步增加图引擎分支、并行汇聚、错误策略与重试测试；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vip.mate.workflow.dify.runtime.DifyGraphConfig;
import vip.mate.workflow.dify.runtime.DifyGraphEngine;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeRegistry;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.DifyRunResult;
import vip.mate.workflow.dify.runtime.DifyVariablePool;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 第 5 步交付物验证：DAG 调度语义、分支 handle、SKIPPED 传播、并行汇聚与错误策略。 */
class DifyGraphEngineTest {

    private ObjectMapper objectMapper;
    private DifyNodeRegistry registry;
    private DifyVariablePool pool;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        registry = new DifyNodeRegistry();
        pool = new DifyVariablePool(objectMapper);
        pool.add("sys.query", "hello");
    }

    @Test
    void runsStartToEndAndPublishesOutputs() throws Exception {
        registry.register(node("start", DifyNodeExecutionType.EXECUTABLE, ctx -> {
            ObjectNode out = objectMapper.createObjectNode();
            out.put("query", ctx.variablePool().get("sys.query").text());
            return DifyNodeResult.success(out);
        }));
        registry.register(node("end", DifyNodeExecutionType.RESPONSE, ctx -> {
            ObjectNode out = objectMapper.createObjectNode();
            out.put("result", ctx.variablePool().get("start.query").text());
            return DifyNodeResult.success(out);
        }));

        DifyRunResult result = engine(graph("""
                {"nodes":[
                  {"id":"start","data":{"type":"start","title":"Start"}},
                  {"id":"end","data":{"type":"end","title":"End"}}
                ],"edges":[
                  {"id":"e1","source":"start","target":"end","sourceHandle":"source","targetHandle":"target"}
                ]}
                """)).run();

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals("hello", result.outputs().path("result").asText());
        assertEquals(2, result.nodeExecutions().size());
        assertEquals("hello", pool.get("start.query").text());
    }

    @Test
    void branchSelectsOnePathAndSkipsTheOther() throws Exception {
        registry.register(node("start", DifyNodeExecutionType.EXECUTABLE,
                ctx -> DifyNodeResult.success(objectMapper.createObjectNode())));
        registry.register(node("if-else", DifyNodeExecutionType.BRANCH,
                ctx -> DifyNodeResult.success(objectMapper.createObjectNode(), "true")));
        registry.register(node("yes", DifyNodeExecutionType.EXECUTABLE,
                ctx -> DifyNodeResult.success(objectMapper.createObjectNode().put("v", "yes"))));
        registry.register(node("no", DifyNodeExecutionType.EXECUTABLE,
                ctx -> DifyNodeResult.success(objectMapper.createObjectNode().put("v", "no"))));
        registry.register(node("join", DifyNodeExecutionType.RESPONSE, ctx -> {
            ObjectNode out = objectMapper.createObjectNode();
            out.put("result", ctx.variablePool().has(List.of("yes", "v")) ? "yes" : "none");
            return DifyNodeResult.success(out);
        }));

        DifyRunResult result = engine(graph("""
                {"nodes":[
                  {"id":"start","data":{"type":"start"}},
                  {"id":"branch","data":{"type":"if-else"}},
                  {"id":"yes","data":{"type":"yes"}},
                  {"id":"no","data":{"type":"no"}},
                  {"id":"join","data":{"type":"join"}}
                ],"edges":[
                  {"id":"e1","source":"start","target":"branch"},
                  {"id":"e2","source":"branch","target":"yes","sourceHandle":"true"},
                  {"id":"e3","source":"branch","target":"no","sourceHandle":"false"},
                  {"id":"e4","source":"yes","target":"join"},
                  {"id":"e5","source":"no","target":"join"}
                ]}
                """)).run();

        assertTrue(result.succeeded(), result.errorMessage());
        assertTrue(result.executedNodeIds().contains("yes"));
        assertFalse(result.executedNodeIds().contains("no"));
        assertTrue(result.skippedNodeIds().contains("no"));
        assertTrue(result.executedNodeIds().contains("join"),
                "join 有一条 TAKEN 入边和一条 SKIPPED 入边，应执行");
        assertEquals("yes", result.outputs().path("result").asText());
    }

    @Test
    void parallelBranchesRunConcurrentlyAndJoinOnce() throws Exception {
        AtomicInteger active = new AtomicInteger();
        AtomicInteger maxActive = new AtomicInteger();
        registry.register(node("start", DifyNodeExecutionType.EXECUTABLE,
                ctx -> DifyNodeResult.success(objectMapper.createObjectNode())));
        for (String type : List.of("left", "right")) {
            registry.register(node(type, DifyNodeExecutionType.EXECUTABLE, ctx -> {
                int now = active.incrementAndGet();
                maxActive.accumulateAndGet(now, Math::max);
                try {
                    Thread.sleep(60);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                active.decrementAndGet();
                return DifyNodeResult.success(objectMapper.createObjectNode().put(type, true));
            }));
        }
        registry.register(node("join", DifyNodeExecutionType.RESPONSE,
                ctx -> DifyNodeResult.success(objectMapper.createObjectNode().put("result", "joined"))));

        DifyRunResult result = engine(graph("""
                {"nodes":[
                  {"id":"start","data":{"type":"start"}},
                  {"id":"l","data":{"type":"left"}},
                  {"id":"r","data":{"type":"right"}},
                  {"id":"join","data":{"type":"join"}}
                ],"edges":[
                  {"id":"e1","source":"start","target":"l"},
                  {"id":"e2","source":"start","target":"r"},
                  {"id":"e3","source":"l","target":"join"},
                  {"id":"e4","source":"r","target":"join"}
                ]}
                """)).run();

        assertTrue(result.succeeded(), result.errorMessage());
        assertTrue(maxActive.get() >= 2, "两个并行分支应同时执行");
        assertEquals(4, result.executedNodeIds().size());
        assertEquals("joined", result.outputs().path("result").asText());
    }

    @Test
    void failureWithoutStrategyAbortsRun() throws Exception {
        registry.register(node("bad", DifyNodeExecutionType.EXECUTABLE,
                ctx -> DifyNodeResult.failed("boom", "RuntimeError")));

        DifyRunResult result = engine(graph("""
                {"nodes":[{"id":"bad","data":{"type":"bad"}}],"edges":[]}
                """)).run();

        assertFalse(result.succeeded());
        assertTrue(result.errorMessage().contains("bad"));
    }

    @Test
    void failBranchStrategyRoutesThroughFailBranchHandle() throws Exception {
        registry.register(node("bad", DifyNodeExecutionType.EXECUTABLE,
                ctx -> DifyNodeResult.failed("boom", "RuntimeError")));
        registry.register(node("recover", DifyNodeExecutionType.RESPONSE,
                ctx -> DifyNodeResult.success(objectMapper.createObjectNode().put("result", "recovered"))));

        DifyRunResult result = engine(graph("""
                {"nodes":[
                  {"id":"bad","data":{"type":"bad","error_strategy":"fail-branch"}},
                  {"id":"recover","data":{"type":"recover"}}
                ],"edges":[
                  {"id":"e1","source":"bad","target":"recover","sourceHandle":"fail-branch"}
                ]}
                """)).run();

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals("recovered", result.outputs().path("result").asText());
        assertEquals("EXCEPTION", result.nodeExecutions().stream()
                .filter(r -> "bad".equals(r.nodeId())).findFirst().orElseThrow().status());
    }

    @Test
    void defaultValueStrategySuppliesFallbackOutputs() throws Exception {
        registry.register(node("bad", DifyNodeExecutionType.EXECUTABLE,
                ctx -> DifyNodeResult.failed("boom", "RuntimeError")));
        registry.register(node("end", DifyNodeExecutionType.RESPONSE,
                ctx -> DifyNodeResult.success(objectMapper.createObjectNode()
                        .put("result", ctx.variablePool().get("bad.value").text()))));

        DifyRunResult result = engine(graph("""
                {"nodes":[
                  {"id":"bad","data":{"type":"bad","error_strategy":"default-value",
                    "default_value":[{"key":"value","value":"fallback","type":"string"}]}},
                  {"id":"end","data":{"type":"end"}}
                ],"edges":[
                  {"id":"e1","source":"bad","target":"end"}
                ]}
                """)).run();

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals("fallback", result.outputs().path("result").asText());
    }

    @Test
    void retryConfigReExecutesFailedNode() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        registry.register(node("flaky", DifyNodeExecutionType.EXECUTABLE, ctx ->
                attempts.incrementAndGet() == 1
                        ? DifyNodeResult.failed("first attempt", "Transient")
                        : DifyNodeResult.success(objectMapper.createObjectNode().put("result", "ok"))));

        DifyRunResult result = engine(graph("""
                {"nodes":[{"id":"flaky","data":{"type":"flaky","retry_config":
                  {"enabled":true,"max_retries":1,"retry_interval":0}}}],"edges":[]}
                """)).run();

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals(2, attempts.get());
        assertEquals(1, result.nodeExecutions().get(0).retryCount());
    }

    @Test
    void unregisteredNodeTypeIsRejectedAtLoad() throws Exception {
        assertThrows(IllegalArgumentException.class,
                () -> engine(graph("""
                        {"nodes":[{"id":"x","data":{"type":"unknown-node"}}],"edges":[]}
                        """)));
    }

    // 修改人:祝奔；时间：2026-12-24T06:32:42.085Z；修改原因/内容：校验执行记录入参快照包含节点补充的提示词详情；代码来源：AI生成
    @Test
    void executionRecordCarriesNodeInputDetails() throws Exception {
        registry.register(new DifyNode() {
            @Override public String type() { return "prompt-node"; }
            @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }
            @Override public DifyNodeResult execute(DifyNodeContext ctx) {
                return DifyNodeResult.success(objectMapper.createObjectNode());
            }
            @Override public JsonNode inputDetails(DifyNodeContext ctx) {
                com.fasterxml.jackson.databind.node.ArrayNode messages = objectMapper.createArrayNode();
                messages.addObject().put("role", "system").put("text", "sys");
                messages.addObject().put("role", "user").put("text", "usr");
                return messages;
            }
        });

        DifyRunResult result = engine(graph("""
                {"nodes":[{"id":"p","data":{"type":"prompt-node","title":"Prompt"}}],"edges":[]}
                """)).run();

        assertTrue(result.succeeded(), result.errorMessage());
        JsonNode prompts = result.nodeExecutions().get(0).inputs().path("prompt_messages");
        assertEquals(2, prompts.size());
        assertEquals("sys", prompts.get(0).path("text").asText());
        assertEquals("usr", prompts.get(1).path("text").asText());
    }

    private DifyNode node(String type, DifyNodeExecutionType executionType,
                          Function<DifyNodeContext, DifyNodeResult> fn) {
        return new DifyNode() {
            @Override public String type() { return type; }
            @Override public DifyNodeExecutionType executionType() { return executionType; }
            @Override public DifyNodeResult execute(DifyNodeContext ctx) { return fn.apply(ctx); }
        };
    }

    private JsonNode graph(String json) throws Exception {
        return objectMapper.readTree(json);
    }

    private DifyGraphEngine engine(JsonNode graph) {
        return new DifyGraphEngine(graph, registry, pool, objectMapper,
                new DifyGraphConfig(4, 0L, 1000), 1L, null);
    }
}
