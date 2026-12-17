package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步实现精简版 DifyGraphEngine：边状态机、分支与 SKIPPED 传播、并行波次、重试与错误策略；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:40:00.000Z；修改原因/内容：重试等待按配置上限截断；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:25:24.845Z；修改原因/内容：第9步合并迭代子图执行记录到父运行轨迹；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:26:15.776Z；修改原因/内容：第9步透传 workspaceId 到子节点上下文；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:33:02.151Z；修改原因/内容：顶层图加载时跳过带 parentId 的迭代子节点及其边；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T04:28:31.765Z；修改原因/内容：第11步支持从指定失败节点重跑并记录失败节点 id；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：支持人工审批 PAUSED 挂起、导出引擎断点与从断点恢复续跑；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：引入节点事件回调，在图执行边界广播节点状态；代码来源：AI生成
import vip.mate.workflow.dify.stream.DifyNodeEventSink;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 精简版 Dify 图执行器。节点按波次并行调度；同一波次全部完成后统一处理边状态，
 * 使并行汇聚的行为可预测。边与节点状态沿用 Dify 的 UNKNOWN / TAKEN / SKIPPED 语义。
 */
public class DifyGraphEngine {

    private enum State {
        UNKNOWN, TAKEN, SKIPPED
    }

    private record GNode(String id, JsonNode data, String type, DifyNodeExecutionType executionType) {
    }

    private static final class GEdge {
        private final String id;
        private final String source;
        private final String target;
        private final String sourceHandle;
        private State state = State.UNKNOWN;

        private GEdge(String id, String source, String target, String sourceHandle) {
            this.id = id;
            this.source = source;
            this.target = target;
            this.sourceHandle = sourceHandle;
        }
    }

    private record Outcome(GNode node, DifyNodeResult result, DifyNodeExecutionRecord record,
                           boolean abort, String errorMessage) {
    }

    private final ObjectMapper objectMapper;
    private final DifyNodeRegistry registry;
    private final DifyVariablePool variablePool;
    private final DifyGraphConfig config;
    private final Long runId;
    private final String conversationId;
    private final Long workspaceId;
    private final String startNodeId;
    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：保存事件回调与发起人信息，供节点上下文透传；代码来源：AI生成
    private final DifyNodeEventSink sink;
    private final String username;
    private final String baseUrl;

    private final Map<String, GNode> nodes = new LinkedHashMap<>();
    private final List<GEdge> edges = new ArrayList<>();
    private final Map<String, List<GEdge>> incoming = new LinkedHashMap<>();
    private final Map<String, List<GEdge>> outgoing = new LinkedHashMap<>();

    private final Set<String> ready = new LinkedHashSet<>();
    private final Set<String> processed = new LinkedHashSet<>();
    private final Set<String> skipped = new LinkedHashSet<>();

    private final List<DifyNodeExecutionRecord> records = new ArrayList<>();
    private final ObjectNode finalOutputs;

    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：暂停态持有者，供 run() 导出断点；代码来源：AI生成
    private String pausedNodeId;
    private DifyPauseRequest pauseRequest;

    public DifyGraphEngine(JsonNode graph, DifyNodeRegistry registry, DifyVariablePool variablePool,
                           ObjectMapper objectMapper) {
        this(graph, registry, variablePool, objectMapper, DifyGraphConfig.defaults(), null, null);
    }

    public DifyGraphEngine(JsonNode graph, DifyNodeRegistry registry, DifyVariablePool variablePool,
                           ObjectMapper objectMapper, DifyGraphConfig config, Long runId, String conversationId) {
        this(graph, registry, variablePool, objectMapper, config, runId, conversationId, null);
    }

    public DifyGraphEngine(JsonNode graph, DifyNodeRegistry registry, DifyVariablePool variablePool,
                           ObjectMapper objectMapper, DifyGraphConfig config, Long runId, String conversationId,
                           Long workspaceId) {
        this(graph, registry, variablePool, objectMapper, config, runId, conversationId, workspaceId, null);
    }

    public DifyGraphEngine(JsonNode graph, DifyNodeRegistry registry, DifyVariablePool variablePool,
                           ObjectMapper objectMapper, DifyGraphConfig config, Long runId, String conversationId,
                           Long workspaceId, String startNodeId) {
        // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：保留原构造器兼容同步路径与单测，默认无事件；代码来源：AI生成
        this(graph, registry, variablePool, objectMapper, config, runId, conversationId,
                workspaceId, startNodeId, DifyNodeEventSink.NOOP, null, null);
    }

    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：新增带事件回调的构造器，供流式运行发送节点与正文增量；代码来源：AI生成
    public DifyGraphEngine(JsonNode graph, DifyNodeRegistry registry, DifyVariablePool variablePool,
                           ObjectMapper objectMapper, DifyGraphConfig config, Long runId, String conversationId,
                           Long workspaceId, String startNodeId, DifyNodeEventSink sink,
                           String username, String baseUrl) {
        this.objectMapper = objectMapper;
        this.registry = registry;
        this.variablePool = variablePool;
        this.config = config;
        this.runId = runId;
        this.conversationId = conversationId;
        this.workspaceId = workspaceId;
        this.startNodeId = startNodeId;
        this.sink = sink == null ? DifyNodeEventSink.NOOP : sink;
        this.username = username;
        this.baseUrl = baseUrl;
        this.finalOutputs = objectMapper.createObjectNode();
        loadGraph(graph);
    }

    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：新增断点恢复构造器，重放已完成节点与边状态但不重复执行；代码来源：AI生成
    /**
     * 从人工审批断点恢复。快照中的 ready/processed/skipped/边状态/变量池/已落地节点记录原样恢复，
     * 暂停节点本身不入 processed，改由服务层注入审批结果后重新调度。
     */
    public DifyGraphEngine(JsonNode graph, DifyNodeRegistry registry, DifyVariablePool variablePool,
                           ObjectMapper objectMapper, DifyGraphConfig config, Long runId, String conversationId,
                           Long workspaceId, DifyNodeEventSink sink, String username, String baseUrl,
                           DifyEngineSnapshot snapshot) {
        this.objectMapper = objectMapper;
        this.registry = registry;
        this.variablePool = variablePool;
        this.config = config;
        this.runId = runId;
        this.conversationId = conversationId;
        this.workspaceId = workspaceId;
        this.startNodeId = snapshot == null ? null : snapshot.pausedNodeId();
        this.sink = sink == null ? DifyNodeEventSink.NOOP : sink;
        this.username = username;
        this.baseUrl = baseUrl;
        this.finalOutputs = objectMapper.createObjectNode();
        loadGraph(graph);
        if (snapshot != null) {
            restoreSnapshot(snapshot);
        }
    }

    private void restoreSnapshot(DifyEngineSnapshot snapshot) {
        if (snapshot.ready() != null) {
            ready.addAll(snapshot.ready());
        }
        if (snapshot.processed() != null) {
            processed.addAll(snapshot.processed());
        }
        if (snapshot.skipped() != null) {
            skipped.addAll(snapshot.skipped());
        }
        if (snapshot.edgeStates() != null) {
            snapshot.edgeStates().forEach((edgeId, state) -> {
                for (GEdge edge : edges) {
                    if (edge.id.equals(edgeId)) {
                        edge.state = State.valueOf(state);
                        break;
                    }
                }
            });
        }
        if (snapshot.finalOutputs() != null && snapshot.finalOutputs().isObject()) {
            snapshot.finalOutputs().fields().forEachRemaining(entry -> finalOutputs.set(entry.getKey(), entry.getValue().deepCopy()));
        }
    }

    public DifyRunResult run() {
        ExecutorService executor = Executors.newFixedThreadPool(config.parallelism());
        String abortMessage = null;
        String failedNodeId = null;
        int steps = 0;
        // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：断点恢复时 processed/边状态已还原，仍按 startNodeId 重新调度暂停节点；代码来源：AI生成
        try {
            if (startNodeId != null && !startNodeId.isBlank()) {
                enqueue(startNodeId);
                incoming.getOrDefault(startNodeId, List.of()).forEach(edge -> edge.state = State.TAKEN);
            } else {
                nodes.keySet().stream()
                        .filter(id -> incoming.getOrDefault(id, List.of()).isEmpty())
                        .forEach(this::enqueue);
            }

            while (!ready.isEmpty()) {
                // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：波次边界检查停止信号，支持流式运行中止；代码来源：AI生成
                if (sink.isStopRequested()) {
                    abortMessage = "运行已中止";
                    break;
                }
                if (++steps > config.maxSteps()) {
                    abortMessage = "超过最大调度步数 " + config.maxSteps();
                    break;
                }
                List<String> wave = new ArrayList<>(ready);
                ready.clear();

                List<CompletableFuture<Outcome>> futures = wave.stream()
                        .map(id -> CompletableFuture.supplyAsync(() -> executeOne(id), executor))
                        .toList();

                boolean aborted = false;
                // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：节点 PAUSED 时不写输出、不推进边，记录暂停节点并终止本轮调度；代码来源：AI生成
                boolean paused = false;
                for (CompletableFuture<Outcome> future : futures) {
                    Outcome outcome = future.join();
                    records.add(outcome.record());
                    records.addAll(outcome.result().childRecords());
                    if (outcome.abort()) {
                        abortMessage = outcome.errorMessage();
                        failedNodeId = outcome.record().nodeId();
                        aborted = true;
                        continue;
                    }
                    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：暂停节点保留在 ready 之外且不计入 processed，供断点重调度；代码来源：AI生成
                    if (outcome.result().status() == DifyNodeResult.Status.PAUSED) {
                        pausedNodeId = outcome.node().id();
                        pauseRequest = outcome.result().pauseRequest();
                        paused = true;
                        continue;
                    }
                    processed.add(outcome.node().id());
                    writeOutputs(outcome.node(), outcome.result());
                    processEdges(outcome.node(), outcome.result());
                }
                if (aborted || paused) {
                    break;
                }
            }
        } finally {
            executor.shutdownNow();
        }

        // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：暂停时导出断点快照，运行态落为 WAITING_APPROVAL；代码来源：AI生成
        if (pausedNodeId != null) {
            DifyEngineSnapshot snapshot = new DifyEngineSnapshot(
                    List.copyOf(ready), List.copyOf(processed), List.copyOf(skipped),
                    edgeStates(), variablePool.checkpoint(), finalOutputs.deepCopy(),
                    pausedNodeId);
            return new DifyRunResult(DifyRunStates.WAITING_APPROVAL, finalOutputs, null,
                    List.copyOf(records), List.copyOf(processed), List.copyOf(skipped),
                    null, pauseRequest, snapshot);
        }
        String state = abortMessage == null ? DifyRunStates.COMPLETED : DifyRunStates.FAILED;
        return new DifyRunResult(
                state,
                finalOutputs,
                abortMessage,
                List.copyOf(records),
                List.copyOf(processed),
                List.copyOf(skipped),
                failedNodeId,
                null,
                null);
    }

    private Map<String, String> edgeStates() {
        Map<String, String> states = new LinkedHashMap<>();
        for (GEdge edge : edges) {
            states.put(edge.id, edge.state.name());
        }
        return states;
    }

    private void loadGraph(JsonNode graph) {
        JsonNode nodeArray = graph.path("nodes");
        JsonNode edgeArray = graph.path("edges");
        if (!nodeArray.isArray() || !edgeArray.isArray()) {
            throw new IllegalArgumentException("graph 必须包含 nodes 与 edges 数组");
        }
        for (JsonNode node : nodeArray) {
            if (!node.path("parentId").asText("").isBlank()) {
                continue;
            }
            String id = node.path("id").asText("");
            JsonNode data = node.path("data");
            String type = data.path("type").asText("");
            DifyNode handler = registry.get(type);
            nodes.put(id, new GNode(id, data, type, handler.executionType()));
            incoming.put(id, new ArrayList<>());
            outgoing.put(id, new ArrayList<>());
        }
        for (JsonNode edge : edgeArray) {
            String source = edge.path("source").asText("");
            String target = edge.path("target").asText("");
            if (!nodes.containsKey(source) || !nodes.containsKey(target)) {
                continue;
            }
            GEdge e = new GEdge(
                    edge.path("id").asText(""),
                    source,
                    target,
                    edge.path("sourceHandle").asText(""));
            edges.add(e);
            outgoing.computeIfAbsent(e.source, key -> new ArrayList<>()).add(e);
            incoming.computeIfAbsent(e.target, key -> new ArrayList<>()).add(e);
        }
    }

    private Outcome executeOne(String nodeId) {
        GNode node = nodes.get(nodeId);
        long start = System.currentTimeMillis();
        DifyNode handler = registry.get(node.type());
        // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：向节点上下文透传事件回调与发起人信息，标题缺省用 nodeId；代码来源：AI生成
        String title = node.data().path("title").asText(node.id());
        DifyNodeContext context = new DifyNodeContext(
                node.id(), node.type(), node.data(), variablePool, runId, conversationId, null,
                workspaceId, sink, username, baseUrl);
        sink.nodeStart(node.id(), node.type(), title);
        // 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：节点执行前快照变量池作为入参，供调试详情展示；代码来源：AI生成
        // 修改人:祝奔；时间：2026-12-17T05:08:30.990Z；修改原因/内容：执行前先对全量快照做遮蔽，执行后按本节点实际读取的 selector 过滤作为入参；代码来源：AI生成
        JsonNode fullSnapshot = variablePool.snapshot();
        variablePool.beginInputCapture();

        int maxRetries = retryMax(node.data());
        int retryCount = 0;
        // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：节点执行前再次检查停止信号，协作式中止运行；代码来源：AI生成
        DifyNodeResult result = sink.isStopRequested()
                ? DifyNodeResult.failed("运行已中止", "RunStopped")
                : handler.execute(context);
        while (result.status() == DifyNodeResult.Status.FAILED && retryCount < maxRetries) {
            // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：停止后不再重试，避免中止被延迟；代码来源：AI生成
            if (sink.isStopRequested()) {
                break;
            }
            retryCount++;
            sleep(Math.min(retryInterval(node.data()), config.retryIntervalCapMs()));
            result = handler.execute(context);
        }
        // 修改人:祝奔；时间：2026-12-17T05:08:30.990Z；修改原因/内容：结束入参采集，仅保留本节点执行期间读取到的变量；代码来源：AI生成
        Set<String> captured = variablePool.endInputCapture();
        JsonNode inputs = variablePool.filterSnapshot(fullSnapshot, captured);

        // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：停止信号优先于错误策略，直接落 ABORTED；代码来源：AI生成
        if (sink.isStopRequested()) {
            return abortOutcome(node, DifyNodeResult.failed("运行已中止", "RunStopped"),
                    "ABORTED", retryCount, start, inputs);
        }

        String status;
        if (result.status() == DifyNodeResult.Status.FAILED) {
            String strategy = node.data().path("error_strategy").asText("");
            if (strategy.isBlank()) {
                status = "FAILED";
                return abortOutcome(node, result, status, retryCount, start, inputs);
            }
            if ("default-value".equals(strategy)) {
                result = DifyNodeResult.success(defaultValueOutputs(node.data()));
                status = "SUCCEEDED";
            } else if ("fail-branch".equals(strategy)) {
                ObjectNode outputs = objectMapper.createObjectNode();
                outputs.put("error_message", result.errorMessage() == null ? "" : result.errorMessage());
                outputs.put("error_type", result.errorType() == null ? "" : result.errorType());
                result = DifyNodeResult.success(outputs, "fail-branch");
                status = "EXCEPTION";
            } else {
                return abortOutcome(node, result, "FAILED", retryCount, start, inputs);
            }
        // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：PAUSED 单独落 WAITING_APPROVAL 节点状态，不进入成功/失败分支；代码来源：AI生成
        } else if (result.status() == DifyNodeResult.Status.PAUSED) {
            status = DifyRunStates.WAITING_APPROVAL;
        } else {
            status = result.status() == DifyNodeResult.Status.SKIPPED ? "SKIPPED" : "SUCCEEDED";
        }

        DifyNodeExecutionRecord record = new DifyNodeExecutionRecord(
                node.id(), node.type(), status, result.outputs(), result.errorMessage(),
                System.currentTimeMillis() - start, null, retryCount, inputs);
        // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：节点执行结束时广播 node_complete，供画布即时着色；代码来源：AI生成
        sink.nodeComplete(node.id(), node.type(), status, record.elapsedMs(), result.errorMessage());
        return new Outcome(node, result, record, false, null);
    }

    private Outcome abortOutcome(GNode node, DifyNodeResult result, String status, int retries,
                                 long start, JsonNode inputs) {
        long elapsedMs = System.currentTimeMillis() - start;
        DifyNodeExecutionRecord record = new DifyNodeExecutionRecord(
                node.id(), node.type(), status, null, result.errorMessage(),
                elapsedMs, null, retries, inputs);
        // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：失败与中止路径同样广播 node_complete，避免画布节点停留在运行中；代码来源：AI生成
        sink.nodeComplete(node.id(), node.type(), status, elapsedMs, result.errorMessage());
        return new Outcome(node, result, record, true,
                "节点 " + node.id() + " 失败且无可用错误策略: " + result.errorMessage());
    }

    private void writeOutputs(GNode node, DifyNodeResult result) {
        if (result.outputs() == null) {
            return;
        }
        result.outputs().fields().forEachRemaining(entry ->
                variablePool.add(List.of(node.id(), entry.getKey()), entry.getValue()));
        if (node.executionType() == DifyNodeExecutionType.RESPONSE
                || "end".equals(node.type()) || "answer".equals(node.type())) {
            result.outputs().fields().forEachRemaining(entry -> finalOutputs.set(entry.getKey(), entry.getValue()));
        }
    }

    private void processEdges(GNode node, DifyNodeResult result) {
        List<GEdge> outs = outgoing.getOrDefault(node.id(), List.of());
        if (result.status() == DifyNodeResult.Status.SKIPPED) {
            for (GEdge edge : outs) {
                markSkipped(edge);
            }
            return;
        }
        if (node.executionType() == DifyNodeExecutionType.BRANCH) {
            String handle = result.selectedHandle();
            if (handle == null || handle.isBlank()) {
                throw new IllegalStateException("分支节点 " + node.id() + " 未选择任何 handle");
            }
            for (GEdge edge : outs) {
                if (handle.equals(edge.sourceHandle)) {
                    markTaken(edge);
                } else {
                    markSkipped(edge);
                }
            }
            return;
        }
        for (GEdge edge : outs) {
            markTaken(edge);
        }
    }

    private void markTaken(GEdge edge) {
        edge.state = State.TAKEN;
        if (isReady(edge.target)) {
            enqueue(edge.target);
        }
    }

    private void markSkipped(GEdge edge) {
        edge.state = State.SKIPPED;
        propagateSkip(edge.target);
    }

    /** 入边仍有 UNKNOWN 时停止；全部 SKIPPED 时跳过节点并继续向下传播；存在 TAKEN 时保持可执行。 */
    private void propagateSkip(String nodeId) {
        List<GEdge> in = incoming.getOrDefault(nodeId, List.of());
        if (in.isEmpty()) {
            return;
        }
        boolean unknown = false;
        boolean taken = false;
        for (GEdge edge : in) {
            if (edge.state == State.UNKNOWN) {
                unknown = true;
            } else if (edge.state == State.TAKEN) {
                taken = true;
            }
        }
        if (unknown || taken || processed.contains(nodeId) || skipped.contains(nodeId)) {
            return;
        }
        skipped.add(nodeId);
        // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：跳过节点不经过 executeOne，补发开始与完成事件以便画布最终着色一致；代码来源：AI生成
        GNode skippedNode = nodes.get(nodeId);
        sink.nodeStart(nodeId, skippedNode.type(), skippedNode.data().path("title").asText(nodeId));
        records.add(new DifyNodeExecutionRecord(nodeId, skippedNode.type(), "SKIPPED",
                null, null, 0, null, 0));
        sink.nodeComplete(nodeId, skippedNode.type(), "SKIPPED", 0L, null);
        for (GEdge edge : outgoing.getOrDefault(nodeId, List.of())) {
            markSkipped(edge);
        }
    }

    private boolean isReady(String nodeId) {
        if (processed.contains(nodeId) || skipped.contains(nodeId) || ready.contains(nodeId)) {
            return false;
        }
        List<GEdge> in = incoming.getOrDefault(nodeId, List.of());
        if (in.isEmpty()) {
            return false;
        }
        boolean hasTaken = false;
        for (GEdge edge : in) {
            if (edge.state == State.UNKNOWN) {
                return false;
            }
            if (edge.state == State.TAKEN) {
                hasTaken = true;
            }
        }
        return hasTaken;
    }

    private void enqueue(String nodeId) {
        if (!processed.contains(nodeId) && !skipped.contains(nodeId)) {
            ready.add(nodeId);
        }
    }

    private ObjectNode defaultValueOutputs(JsonNode data) {
        ObjectNode outputs = objectMapper.createObjectNode();
        for (JsonNode item : data.path("default_value")) {
            String key = item.path("key").asText("");
            if (key.isBlank()) {
                continue;
            }
            JsonNode value = item.path("value");
            String type = item.path("type").asText("");
            if (value.isTextual() && (type.startsWith("array") || "object".equals(type))) {
                try {
                    value = objectMapper.readTree(value.asText());
                } catch (Exception ignored) {
                    // keep original textual value when it is not valid JSON
                }
            }
            outputs.set(key, value);
        }
        return outputs;
    }

    private static int retryMax(JsonNode data) {
        JsonNode retry = data.path("retry_config");
        if (!retry.path("enabled").asBoolean(false)) {
            return 0;
        }
        return Math.max(0, retry.path("max_retries").asInt(0));
    }

    private static long retryInterval(JsonNode data) {
        return Math.max(0, data.path("retry_config").path("retry_interval").asLong(0));
    }

    private void sleep(long millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
