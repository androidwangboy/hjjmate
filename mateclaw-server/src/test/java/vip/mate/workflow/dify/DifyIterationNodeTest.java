package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-09T03:28:00.905Z；修改原因/内容：第9步增加迭代子图顺序执行、结果聚合与错误模式测试；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:28:25.198Z；修改原因/内容：移除指向不存在节点的测试边；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:33:57.182Z；修改原因/内容：增加 end 节点以输出迭代聚合结果；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T09:31:51.735Z；修改原因/内容：覆盖 output_selector 缺失时回退到 item 的行为；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T10:15:53.215Z；修改原因/内容：覆盖 answer 节点 output selector 别名解析；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T10:33:18.221Z；修改原因/内容：覆盖界面生成 answer-2 节点且 selector 名与运行时键不一致时迭代输出回退；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T01:47:54.457Z；修改原因/内容：注册表增加专家节点端口参数并提供测试桩；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
// 修改人:祝奔；时间：2026-12-14T07:24:37.246Z；修改原因/内容：增加并行迭代测试所需的节点输出与并发工具；代码来源：AI生成
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vip.mate.workflow.dify.runtime.*;
import vip.mate.workflow.dify.runtime.nodes.DifyNodeRegistries;
import vip.mate.workflow.dify.service.DifyModelMappingPort;

import java.util.List;
import java.util.Map;
import java.util.Optional;
// 修改人:祝奔；时间：2026-12-14T07:24:37.246Z；修改原因/内容：增加并行迭代测试所需的并发工具；代码来源：AI生成
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** 第 9 步交付物验证：iteration 识别 parentId 子图、逐项注入 item/index、聚合结果并回传轨迹。 */
class DifyIterationNodeTest {

    private ObjectMapper objectMapper;
    private DifyVariablePool pool;

    @BeforeEach
    void setUp() throws Exception {
        objectMapper = new ObjectMapper();
        pool = new DifyVariablePool(objectMapper);
        pool.add("source.items", objectMapper.readTree("[1,2,3]"));
    }

    @Test
    void sequentialIterationAggregatesOutputsAndChildRecords() throws Exception {
        JsonNode graph = graph("template-transform", "terminated");
        DifyRunResult result = run(graph);

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals(3, result.outputs().path("output").size());
        assertEquals("item=1", result.outputs().path("output").get(0).asText());
        assertEquals("item=3", result.outputs().path("output").get(2).asText());

        long childRecords = result.nodeExecutions().stream()
                .filter(record -> "template-1".equals(record.nodeId()))
                .count();
        assertEquals(3, childRecords);
        assertTrue(result.nodeExecutions().stream()
                .filter(record -> "template-1".equals(record.nodeId()))
                .allMatch(record -> record.iterationIndex() != null));
    }

    @Test
    void missingOutputSelectorFallsBackToCurrentItem() throws Exception {
        JsonNode graph = objectMapper.readTree(graph("template-transform", "terminated").toString()
                .replace("\"output_selector\":[\"template-1\",\"output\"],", ""));
        DifyRunResult result = run(graph);

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals(3, result.outputs().path("output").size());
        assertEquals(1, result.outputs().path("output").get(0).asInt());
    }

    @Test
    void answerNodeOutputSelectorAliasResolvesAnswerKey() throws Exception {
        JsonNode graph = graph("answer", "terminated");
        DifyRunResult result = run(graph);

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals(3, result.outputs().path("output").size());
        assertTrue(result.outputs().path("output").get(0).isTextual());
    }

    @Test
    void declaredOutputNameFallsBackToAnswerNodeRuntimeKey() throws Exception {
        JsonNode graph = objectMapper.readTree(graph("answer", "terminated").toString()
                .replace("template-1", "answer-2")
                .replace("\"output_selector\":[\"answer-2\",\"output\"]",
                        "\"output_selector\":[\"answer-2\",\"结果\"]"));
        DifyRunResult result = run(graph);

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals(3, result.outputs().path("output").size());
        assertTrue(result.outputs().path("output").get(0).isTextual());
    }

    @Test
    void terminatedErrorModeFailsTheIteration() throws Exception {
        JsonNode graph = graph("failing-node", "terminated");
        DifyRunResult result = run(graph, registryFor(graph, true));
        assertFalse(result.succeeded());
    }

    @Test
    void continueOnErrorKeepsNullOutputs() throws Exception {
        JsonNode graph = graph("failing-node", "continue-on-error");
        DifyRunResult result = run(graph, registryFor(graph, true));
        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals(3, result.outputs().path("output").size());
        assertTrue(result.outputs().path("output").get(0).isNull());
    }

    // 修改人:祝奔；时间：2026-12-14T07:24:37.246Z；修改原因/内容：验证最大并行数生效且并行执行后输出与轨迹仍按迭代顺序聚合；代码来源：AI生成
    @Test
    void parallelIterationRespectsParallelNumsAndKeepsIndexOrder() throws Exception {
        JsonNode graph = objectMapper.readTree(graph("probe", "terminated").toString()
                .replace("\"is_parallel\":false", "\"is_parallel\":true,\"parallel_nums\":2"));
        AtomicInteger active = new AtomicInteger();
        CountDownLatch twoConcurrent = new CountDownLatch(1);
        DifyNode probe = new DifyNode() {
            @Override public String type() { return "probe"; }
            @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }
            @Override public DifyNodeResult execute(DifyNodeContext context) {
                if (active.incrementAndGet() >= 2) twoConcurrent.countDown();
                try {
                    twoConcurrent.await(1, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    active.decrementAndGet();
                }
                ObjectNode outputs = objectMapper.createObjectNode();
                int index = context.variablePool().get(List.of("iter-1", "index")).value().asInt();
                outputs.put("output", "ok-" + index);
                return DifyNodeResult.success(outputs);
            }
        };
        DifyNodeRegistry registry = registryFor(graph, false);
        registry.register(probe);
        DifyRunResult result = run(graph, registry);

        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals(0, twoConcurrent.getCount(), "parallel_nums=2 时应有两个迭代项并发执行");
        assertEquals(3, result.outputs().path("output").size());
        assertEquals("ok-0", result.outputs().path("output").get(0).asText());
        assertEquals("ok-2", result.outputs().path("output").get(2).asText());
        List<Integer> indexes = result.nodeExecutions().stream()
                .filter(record -> "template-1".equals(record.nodeId()))
                .map(DifyNodeExecutionRecord::iterationIndex)
                .toList();
        assertEquals(List.of(0, 1, 2), indexes);
    }

    private DifyRunResult run(JsonNode graph) throws Exception {
        return run(graph, registryFor(graph, false));
    }

    private DifyRunResult run(JsonNode graph, DifyNodeRegistry registry) {
        return new DifyGraphEngine(graph, registry, pool, objectMapper,
                new DifyGraphConfig(4, 0L, 1000), 1L, null, 42L).run();
    }

    private DifyNodeRegistry registryFor(JsonNode graph, boolean addFailingNode) {
        DifyNodeRegistry registry = DifyNodeRegistries.full(
                (providerId, modelId, messages, params) -> "ok",
                (DifyModelMappingPort) (workspaceId, provider, model) -> Optional.empty(),
                request -> new DifyHttpPort.Response(200, "{}", Map.of()),
                (language, code, inputs, timeout) -> objectMapper.createObjectNode(),
                (agentId, prompt, conversationId, workspaceId) ->
                        new DifyAgentPort.AgentReply("ok", "", Map.of()),
                request -> new DifyKnowledgeRetrievalPort.RetrievalResult(java.util.List.of()));
        if (addFailingNode) {
            registry.register(new DifyNode() {
                @Override public String type() { return "failing-node"; }
                @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }
                @Override public DifyNodeResult execute(DifyNodeContext context) {
                    return DifyNodeResult.failed("child failed", "TestError");
                }
            });
        }
        return DifyNodeRegistries.withIteration(registry, graph, new DifyGraphConfig(4, 0L, 1000));
    }

    private JsonNode graph(String childType, String errorMode) throws Exception {
        return objectMapper.readTree("""
                {
                  "nodes": [
                    {"id":"start-1","data":{"type":"start","title":"Start"}},
                    {"id":"iter-1","data":{"type":"iteration","title":"Iteration",
                      "iterator_selector":["source","items"],
                      "output_selector":["template-1","output"],
                      "start_node_id":"iter-start-1",
                      "error_handle_mode":"%s",
                      "flatten_output":true,"is_parallel":false}},
                    {"id":"end-1","data":{"type":"end","title":"End",
                      "outputs":[{"variable":"output","value_selector":["iter-1","output"]}]}},
                    {"id":"iter-start-1","parentId":"iter-1","data":{"type":"iteration-start"}},
                    {"id":"template-1","parentId":"iter-1","data":{"type":"%s",
                      "template":"item={{ arg1 }}",
                      "variables":[{"variable":"arg1","value_selector":["iter-1","item"]}]}}
                  ],
                  "edges": [
                    {"id":"e1","source":"start-1","target":"iter-1","sourceHandle":"source","targetHandle":"target"},
                    {"id":"e0","source":"iter-1","target":"end-1","sourceHandle":"source","targetHandle":"target"},
                    {"id":"e2","source":"iter-start-1","target":"template-1",
                     "sourceHandle":"source","targetHandle":"target","data":{"isInIteration":true}}
                  ]
                }
                """.formatted(errorMode, childType));
    }
}
