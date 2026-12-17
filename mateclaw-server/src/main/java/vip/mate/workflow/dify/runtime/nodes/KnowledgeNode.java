package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T03:17:54.448Z；修改原因/内容：创建知识检索节点占位实现；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：实现知识检索节点：单条输入变量解析查询词、调用知识检索端口并输出 result/text/count；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import vip.mate.workflow.dify.runtime.DifyKnowledgeRetrievalPort;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.ObjectMapperHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * knowledge-retrieval 节点：从单条输入变量取查询词，检索本项目知识库并输出命中记录。
 */
@Slf4j
public class KnowledgeNode implements DifyNode {

    private static final int DEFAULT_TOP_K = 5;

    private final DifyKnowledgeRetrievalPort retrievalPort;

    public KnowledgeNode(DifyKnowledgeRetrievalPort retrievalPort) {
        this.retrievalPort = retrievalPort;
    }

    @Override
    public String type() {
        return "knowledge-retrieval";
    }

    @Override
    public DifyNodeExecutionType executionType() {
        return DifyNodeExecutionType.EXECUTABLE;
    }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        if (retrievalPort == null) {
            return DifyNodeResult.failed("知识检索节点未配置检索端口", "InvalidKnowledgePort");
        }
        List<String> datasetRefs = datasetRefs(context.nodeData().path("dataset_ids"));
        if (datasetRefs.isEmpty()) {
            return DifyNodeResult.failed("知识检索节点缺少知识库", "MissingDataset");
        }
        String query = resolveQuery(context);
        // 修改人:祝奔；时间：2026-12-17T05:59:47.493Z；修改原因/内容：入参查询词为空时不再报 MissingQuery，跳过检索直接返回成功空结果；代码来源：AI生成
        DifyKnowledgeRetrievalPort.RetrievalResult retrieval = null;
        if (query != null && !query.isBlank()) {
            // single 对应单路检索（语义），multiple 对应多路检索（混合）。
            String mode = "single".equalsIgnoreCase(context.nodeData().path("retrieval_mode").asText("multiple"))
                    ? "semantic" : "hybrid";
            JsonNode config = context.nodeData().path("multiple_retrieval_config");
            int topK = config.path("top_k").asInt(DEFAULT_TOP_K);
            if (topK < 1) topK = DEFAULT_TOP_K;
            double threshold = config.hasNonNull("score_threshold") ? config.path("score_threshold").asDouble(0d) : 0d;
            threshold = Math.max(0d, Math.min(1d, threshold));

            try {
                retrieval = retrievalPort.retrieve(new DifyKnowledgeRetrievalPort.RetrievalRequest(
                        query, datasetRefs, mode, topK, threshold, context.workspaceId()));
            } catch (Exception e) {
                log.error("知识检索 节点调用失败", e);
                return DifyNodeResult.failed("知识检索失败: " + e.getMessage(), "KnowledgeRetrievalFailed");
            }
        }

        List<Map<String, Object>> rows = retrieval == null || retrieval.records() == null
                ? List.of() : retrieval.records();
        ObjectNode outputs = context.variablePool().objectNode();
        ArrayNode records = context.variablePool().arrayNode();
        StringBuilder text = new StringBuilder();
        for (Map<String, Object> row : rows) {
            records.add(ObjectMapperHolder.MAPPER.valueToTree(row));
            Object snippet = row.get("snippet");
            if (snippet != null && text.length() < 8000) {
                if (text.length() > 0) text.append('\n');
                text.append(snippet);
            }
        }
        outputs.set("result", records);
        outputs.put("text", text.toString());
        outputs.put("count", rows.size());
        return DifyNodeResult.success(outputs);
    }

    private static List<String> datasetRefs(JsonNode ids) {
        List<String> refs = new ArrayList<>();
        if (ids.isArray()) {
            ids.forEach(item -> {
                String value = item.asText("").trim();
                if (!value.isEmpty()) refs.add(value);
            });
        } else if (!ids.isMissingNode() && !ids.isNull() && !ids.asText().isBlank()) {
            refs.add(ids.asText().trim());
        }
        return refs;
    }

    /** 输入变量只允许一条；兼容旧 DSL 中的 query_variable_selector。 */
    private static String resolveQuery(DifyNodeContext context) {
        JsonNode variables = context.nodeData().path("variables");
        if (variables.isArray() && !variables.isEmpty()) {
            return resolveSelector(context, variables.get(0).path("value_selector"));
        }
        return resolveSelector(context, context.nodeData().path("query_variable_selector"));
    }

    private static String resolveSelector(DifyNodeContext context, JsonNode selector) {
        if (!selector.isArray() || selector.isEmpty()) return "";
        List<String> parts = new ArrayList<>();
        selector.forEach(part -> parts.add(part.asText()));
        var segment = context.variablePool().get(parts);
        if (segment == null || segment.value() == null || segment.value().isNull()) return "";
        JsonNode value = segment.value();
        return value.isTextual() ? value.asText() : value.toString();
    }
}
