package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T03:24:55.891Z；修改原因/内容：第9步实现 iteration 容器节点：识别 parentId 子图、顺序执行、结果聚合并回传子图轨迹；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:27:01.743Z；修改原因/内容：移除多余的占位内部类；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:30:21.337Z；修改原因/内容：修复数组展平时的 addAll 类型不匹配；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:33:33.381Z；修改原因/内容：子图节点副本移除 parentId，避免被引擎当作子节点跳过；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T09:11:09.856Z；修改原因/内容：iterator_selector 校验失败时带出实际 selector，便于定位配置错误；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T10:15:53.215Z；修改原因/内容：output_selector 缺失回退 item，并兼容旧草稿把 answer 输出写成 output 的 selector；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** iteration 容器节点：每项创建独立变量池副本，从 start_node_id 进入子图顺序执行。 */
public class IterationNode implements DifyNode {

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

        int index = 0;
        for (JsonNode item : iterator.value()) {
            DifyVariablePool childPool = context.variablePool().copy();
            childPool.add(List.of(iterationId, "index"), index);
            childPool.add(List.of(iterationId, "item"), item);

            DifyGraphEngine childEngine = new DifyGraphEngine(childGraph, registry, childPool,
                    ObjectMapperHolder.MAPPER, config, context.runId(), context.conversationId(),
                    context.workspaceId());
            DifyRunResult childResult = childEngine.run();
            for (DifyNodeExecutionRecord record : childResult.nodeExecutions()) {
                childRecords.add(new DifyNodeExecutionRecord(record.nodeId(), record.nodeType(), record.status(),
                        record.outputs(), record.errorMessage(), record.elapsedMs(), index, record.retryCount()));
            }

            if (childResult.succeeded()) {
                JsonNode outputSelector = context.nodeData().path("output_selector");
                if (!outputSelector.isArray() || outputSelector.isEmpty()) {
                    outputSelector = ObjectMapperHolder.MAPPER.createArrayNode().add(iterationId).add("item");
                }
                List<String> outputParts = parts(outputSelector);
                DifySegment output = childPool.get(outputParts);
                // 旧草稿常把 answer 节点输出写成 output；服务端实际键为 answer，这里做兼容。
                if (output == null && outputParts.size() >= 2 && "output".equals(outputParts.get(1))) {
                    List<String> alias = new ArrayList<>(outputParts);
                    alias.set(1, "answer");
                    output = childPool.get(alias);
                }
                outputs.add(output == null || output.value() == null
                        ? ObjectMapperHolder.MAPPER.nullNode() : output.value().deepCopy());
            } else if ("terminated".equals(errorMode)) {
                return DifyNodeResult.failed("迭代第 " + index + " 项失败: " + childResult.errorMessage(),
                        "IterationFailed");
            } else if ("continue-on-error".equals(errorMode)) {
                outputs.addNull();
            }
            index++;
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

    private static List<String> parts(JsonNode selector) {
        List<String> result = new ArrayList<>();
        if (selector.isArray()) {
            selector.forEach(item -> result.add(item.asText()));
        }
        return result;
    }
}
