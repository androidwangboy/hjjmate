package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T03:24:55.891Z；修改原因/内容：第9步实现 iteration 容器节点：识别 parentId 子图、顺序执行、结果聚合并回传子图轨迹；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:27:01.743Z；修改原因/内容：移除多余的占位内部类；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:30:21.337Z；修改原因/内容：修复数组展平时的 addAll 类型不匹配；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:33:33.381Z；修改原因/内容：子图节点副本移除 parentId，避免被引擎当作子节点跳过；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T09:11:09.856Z；修改原因/内容：iterator_selector 校验失败时带出实际 selector，便于定位配置错误；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T10:15:53.215Z；修改原因/内容：output_selector 缺失回退 item，并兼容旧草稿把 answer 输出写成 output 的 selector；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T10:32:54.236Z；修改原因/内容：修复迭代 output_selector 输出名与节点实际写入键不一致导致取空：统一走容错解析，兼容 answer/output 别名、常见输出键与节点唯一输出；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T10:36:29.317Z；修改原因/内容：唯一输出回退改为按实际键读取以保留 Segment 类型；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
// 修改人:祝奔；时间：2026-12-14T07:24:37.246Z；修改原因/内容：引入有界线程池实现迭代项并行执行；代码来源：AI生成
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
// 修改人:祝奔；时间：2026-12-17T10:04:04.290Z；修改原因/内容：R3 为迭代 future.get 引入超时与 TimeUnit；代码来源：AI生成
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

// 修改人:祝奔；时间：2026-12-14T07:24:37.246Z；修改原因/内容：迭代支持按配置并行执行，更新类说明；代码来源：AI生成
/** iteration 容器节点：每项创建独立变量池副本，从 start_node_id 进入子图执行；支持按配置串行或有界并行。 */
public class IterationNode implements DifyNode {

    // 修改人:祝奔；时间：2026-12-14T07:24:37.246Z；修改原因/内容：单次迭代项执行结果，供串行/并行共用并按 index 保序聚合；代码来源：AI生成
    private record ItemOutcome(int index, boolean succeeded, JsonNode output,
                               List<DifyNodeExecutionRecord> records, String errorMessage) {
    }

    // 迭代项并行上限，避免 parallel_nums 过大导致线程与下游调用被打爆。
    private static final int MAX_PARALLEL_ITEMS = 10;

    private final JsonNode fullGraph;
    private final DifyGraphConfig config;
    private DifyNodeRegistry registry;

    public IterationNode(JsonNode fullGraph, DifyGraphConfig config) {
        this.fullGraph = fullGraph;
        this.config = config;
    }

    public void configure(DifyNodeRegistry registry) {
        this.registry = registry;
    }

    @Override public String type() { return "iteration"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.CONTAINER; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        if (registry == null) {
            return DifyNodeResult.failed("迭代节点未配置子图注册表", "InvalidIteration");
        }
        String iterationId = context.nodeId();
        String startNodeId = context.nodeData().path("start_node_id").asText("");
        if (startNodeId.isBlank()) {
            return DifyNodeResult.failed("iteration 缺少 start_node_id", "StartNodeIdNotFound");
        }

        DifySegment iterator = context.variablePool().get(parts(context.nodeData().path("iterator_selector")));
        if (iterator == null || iterator.value() == null || !iterator.value().isArray()) {
            return DifyNodeResult.failed("iterator_selector 不是数组或不存在: "
                    + context.nodeData().path("iterator_selector").toString(), "InvalidIterator");
        }

        JsonNode childGraph = buildChildGraph(iterationId, startNodeId);
        ArrayNode outputs = ObjectMapperHolder.MAPPER.createArrayNode();
        List<DifyNodeExecutionRecord> childRecords = new ArrayList<>();
        String errorMode = context.nodeData().path("error_handle_mode").asText("terminated");
        boolean flatten = context.nodeData().path("flatten_output").asBoolean(true);

        // 修改人:祝奔；时间：2026-12-14T07:24:37.246Z；修改原因/内容：按 is_parallel/parallel_nums 有界并发执行迭代项，并按 index 保序聚合输出与轨迹；代码来源：AI生成
        int itemCount = iterator.value().size();
        // 修改人:祝奔；时间：2026-12-17T10:04:04.290Z；修改原因/内容：R3 迭代条目硬上限——超大数组直接拒绝，避免提交百万任务及逐项深拷贝整池/新建引擎打爆资源；代码来源：AI生成
        int maxItems = config.maxIterationItems();
        if (itemCount > maxItems) {
            return DifyNodeResult.failed("迭代条目数 " + itemCount + " 超过上限 " + maxItems, "IterationLimitExceeded");
        }
        boolean parallel = context.nodeData().path("is_parallel").asBoolean(false);
        int requestedNums = context.nodeData().path("parallel_nums").asInt(1);
        int parallelNums = Math.max(1, Math.min(requestedNums, Math.min(itemCount, MAX_PARALLEL_ITEMS)));
        ExecutorService pool = parallel && itemCount > 1 ? Executors.newFixedThreadPool(parallelNums) : null;
        List<Future<ItemOutcome>> futures = new ArrayList<>();
        // 修改人:祝奔；时间：2026-12-17T10:04:04.290Z；修改原因/内容：R3 整次迭代设墙钟截止时间，单项 future.get 按剩余预算等待，避免子图卡住导致永久挂起；代码来源：AI生成
        long iterationDeadline = System.currentTimeMillis() + config.iterationTimeoutMs();
        try {
            int index = 0;
            for (JsonNode item : iterator.value()) {
                final int itemIndex = index++;
                // 修改人:祝奔；时间：2026-12-17T10:04:04.290Z；修改原因/内容：串行路径逐项执行前检查截止时间，避免卡死子图在提交阶段无限阻塞；代码来源：AI生成
                if (pool == null && System.currentTimeMillis() >= iterationDeadline) {
                    return DifyNodeResult.failed("迭代执行超时 " + config.iterationTimeoutMs() + "ms", "IterationTimeout");
                }
                if (pool == null) {
                    futures.add(CompletableFuture.completedFuture(executeItem(item, itemIndex, iterationId,
                            childGraph, context.variablePool(), context.nodeData(), context.runId(),
                            context.conversationId(), context.workspaceId())));
                } else {
                    futures.add(pool.submit(() -> executeItem(item, itemIndex, iterationId, childGraph,
                            context.variablePool(), context.nodeData(), context.runId(),
                            context.conversationId(), context.workspaceId())));
                }
            }
            for (Future<ItemOutcome> future : futures) {
                ItemOutcome outcome;
                try {
                    long remaining = iterationDeadline - System.currentTimeMillis();
                    if (remaining <= 0) {
                        futures.forEach(f -> f.cancel(true));
                        return DifyNodeResult.failed("迭代执行超时 " + config.iterationTimeoutMs() + "ms", "IterationTimeout");
                    }
                    outcome = future.get(remaining, TimeUnit.MILLISECONDS);
                } catch (TimeoutException e) {
                    futures.forEach(f -> f.cancel(true));
                    return DifyNodeResult.failed("迭代项执行超时 " + config.iterationTimeoutMs() + "ms", "IterationTimeout");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    futures.forEach(f -> f.cancel(true));
                    return DifyNodeResult.failed("迭代执行被中断", "IterationInterrupted");
                } catch (ExecutionException e) {
                    futures.forEach(f -> f.cancel(true));
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    return DifyNodeResult.failed("迭代项执行异常: " + cause.getMessage(), "IterationException");
                }
                childRecords.addAll(outcome.records());
                if (outcome.succeeded()) {
                    outputs.add(outcome.output());
                } else if ("terminated".equals(errorMode)) {
                    // 并行模式下所有项已提交；按 index 顺序遇到首个失败即返回，与串行语义一致。
                    return DifyNodeResult.failed("迭代第 " + outcome.index() + " 项失败: " + outcome.errorMessage(),
                            "IterationFailed");
                } else if ("continue-on-error".equals(errorMode)) {
                    outputs.addNull();
                }
            }
        } finally {
            if (pool != null) pool.shutdownNow();
        }

        JsonNode finalOutput = outputs;
        if (flatten && !outputs.isEmpty() && allArrays(outputs)) {
            ArrayNode flattened = ObjectMapperHolder.MAPPER.createArrayNode();
            outputs.forEach(item -> item.forEach(flattened::add));
            finalOutput = flattened;
        }

        ObjectNode result = context.variablePool().objectNode();
        result.set("output", finalOutput);
        return new DifyNodeResult(DifyNodeResult.Status.SUCCEEDED, result, null, null, null, childRecords);
    }

    // 修改人:祝奔；时间：2026-12-14T07:24:37.246Z；修改原因/内容：抽出单次迭代项执行逻辑，供串行与并行模式共用并保留入参快照；代码来源：AI生成
    private ItemOutcome executeItem(JsonNode item, int index, String iterationId, JsonNode childGraph,
                                    DifyVariablePool parentPool, JsonNode nodeData,
                                    Long runId, String conversationId, Long workspaceId) {
        DifyVariablePool childPool = parentPool.copy();
        childPool.add(List.of(iterationId, "index"), index);
        childPool.add(List.of(iterationId, "item"), item);

        DifyGraphEngine childEngine = new DifyGraphEngine(childGraph, registry, childPool,
                ObjectMapperHolder.MAPPER, config, runId, conversationId, workspaceId);
        DifyRunResult childResult = childEngine.run();
        List<DifyNodeExecutionRecord> records = new ArrayList<>();
        for (DifyNodeExecutionRecord record : childResult.nodeExecutions()) {
            records.add(new DifyNodeExecutionRecord(record.nodeId(), record.nodeType(), record.status(),
                    record.outputs(), record.errorMessage(), record.elapsedMs(), index, record.retryCount(), record.inputs()));
        }
        if (!childResult.succeeded()) {
            return new ItemOutcome(index, false, null, records, childResult.errorMessage());
        }

        JsonNode outputSelector = nodeData.path("output_selector");
        if (!outputSelector.isArray() || outputSelector.isEmpty()) {
            outputSelector = ObjectMapperHolder.MAPPER.createArrayNode().add(iterationId).add("item");
        }
        DifySegment output = resolveOutput(childPool, parts(outputSelector));
        JsonNode value = output == null || output.value() == null
                ? ObjectMapperHolder.MAPPER.nullNode() : output.value().deepCopy();
        return new ItemOutcome(index, true, value, records, null);
    }

    private JsonNode buildChildGraph(String iterationId, String startNodeId) {
        Set<String> childIds = new HashSet<>();
        for (JsonNode node : fullGraph.path("nodes")) {
            String id = node.path("id").asText("");
            String parentId = node.path("parentId").asText("");
            if (startNodeId.equals(id) || iterationId.equals(parentId)) {
                childIds.add(id);
            }
        }
        ArrayNode childNodes = ObjectMapperHolder.MAPPER.createArrayNode();
        for (JsonNode node : fullGraph.path("nodes")) {
            if (childIds.contains(node.path("id").asText(""))) {
                ObjectNode copy = (ObjectNode) node.deepCopy();
                copy.remove("parentId");
                childNodes.add(copy);
            }
        }
        ArrayNode childEdges = ObjectMapperHolder.MAPPER.createArrayNode();
        for (JsonNode edge : fullGraph.path("edges")) {
            if (childIds.contains(edge.path("source").asText(""))
                    && childIds.contains(edge.path("target").asText(""))) {
                childEdges.add(edge.deepCopy());
            }
        }
        ObjectNode graph = ObjectMapperHolder.MAPPER.createObjectNode();
        graph.set("nodes", childNodes);
        graph.set("edges", childEdges);
        return graph;
    }

    private static boolean allArrays(ArrayNode outputs) {
        for (JsonNode item : outputs) {
            if (!item.isArray()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 解析迭代输出：先按 selector 精确取值；取不到时兼容 answer 节点的 output 别名、
     * 常见输出键以及节点实际写入的唯一变量，避免界面声明名与运行时键不一致导致输出为 null。
     */
    private static DifySegment resolveOutput(DifyVariablePool pool, List<String> selector) {
        DifySegment exact = pool.get(selector);
        if (exact != null || selector.size() < 2) {
            return exact;
        }
        String nodeId = selector.get(0);
        String name = selector.get(1);
        if ("output".equals(name)) {
            DifySegment alias = pool.get(List.of(nodeId, "answer"));
            if (alias != null) {
                return alias;
            }
        }
        Map<String, JsonNode> nodeOutputs = pool.getByPrefix(nodeId);
        for (String candidate : List.of("answer", "result", "text", "output")) {
            if (!candidate.equals(name)) {
                DifySegment fallback = pool.get(List.of(nodeId, candidate));
                if (fallback != null) {
                    return fallback;
                }
            }
        }
        return nodeOutputs.isEmpty() ? null : pool.get(List.of(nodeId, nodeOutputs.keySet().iterator().next()));
    }

    private static List<String> parts(JsonNode selector) {
        List<String> result = new ArrayList<>();
        if (selector.isArray()) {
            selector.forEach(item -> result.add(item.asText()));
        }
        return result;
    }
}
