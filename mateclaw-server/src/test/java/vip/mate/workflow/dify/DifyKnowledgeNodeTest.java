package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：新增知识检索节点测试，覆盖单条输入变量解析、旧字段兼容与失败分支；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.TextNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vip.mate.workflow.dify.runtime.DifyKnowledgeRetrievalPort;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.DifyVariablePool;
import vip.mate.workflow.dify.runtime.nodes.KnowledgeNode;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class DifyKnowledgeNodeTest {

    private ObjectMapper objectMapper;
    private DifyVariablePool pool;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        pool = new DifyVariablePool(objectMapper);
        pool.add(List.of("start-1", "query"), new TextNode("架构说明"));
        pool.add(List.of("start-1", "other"), new TextNode("另一个值"));
    }

    @Test
    void usesOnlyFirstInputVariableAsQuery() throws Exception {
        AtomicReference<DifyKnowledgeRetrievalPort.RetrievalRequest> captured = new AtomicReference<>();
        DifyKnowledgeRetrievalPort port = request -> {
            captured.set(request);
            return records();
        };
        DifyNode node = new KnowledgeNode(port);
        DifyNodeResult result = run(node, """
                {"dataset_ids":["7"],
                 "variables":[{"variable":"query","value_selector":["start-1","query"]},
                              {"variable":"ignored","value_selector":["start-1","other"]}],
                 "retrieval_mode":"multiple",
                 "multiple_retrieval_config":{"top_k":3,"score_threshold":0.2}}
                """);

        assertEquals(DifyNodeResult.Status.SUCCEEDED, result.status());
        assertEquals("架构说明", captured.get().query());
        assertEquals(List.of("7"), captured.get().datasetRefs());
        assertEquals("hybrid", captured.get().mode());
        assertEquals(3, captured.get().topK());
        assertEquals(0.2d, captured.get().scoreThreshold(), 0.0001d);
        assertEquals(Long.valueOf(42L), captured.get().workspaceId());
        assertEquals(1, result.outputs().path("count").asInt());
        assertTrue(result.outputs().path("text").asText().contains("答案片段"));
        assertEquals("架构说明", result.outputs().path("result").get(0).path("title").asText());
    }

    @Test
    void fallsBackToLegacyQuerySelectorAndSingleMode() throws Exception {
        AtomicReference<DifyKnowledgeRetrievalPort.RetrievalRequest> captured = new AtomicReference<>();
        DifyKnowledgeRetrievalPort port = request -> {
            captured.set(request);
            return records();
        };
        DifyNodeResult result = run(new KnowledgeNode(port), """
                {"dataset_ids":["7"],"query_variable_selector":["start-1","query"],"retrieval_mode":"single"}
                """);

        assertEquals(DifyNodeResult.Status.SUCCEEDED, result.status());
        assertEquals("架构说明", captured.get().query());
        assertEquals("semantic", captured.get().mode());
        assertEquals(5, captured.get().topK());
        assertEquals(0d, captured.get().scoreThreshold(), 0.0001d);
    }

    @Test
    void failsWhenDatasetMissing() throws Exception {
        DifyNodeResult result = run(new KnowledgeNode(request -> records()),
                "{\"variables\":[{\"variable\":\"query\",\"value_selector\":[\"start-1\",\"query\"]}]}");
        assertEquals(DifyNodeResult.Status.FAILED, result.status());
        assertEquals("MissingDataset", result.errorType());
    }

    // 修改人:祝奔；时间：2026-12-17T05:59:47.493Z；修改原因/内容：入参查询词为空改为成功返回空结果，同步更新测试断言；代码来源：AI生成
    @Test
    void succeedsWithEmptyResultWhenQueryVariableMissing() throws Exception {
        AtomicReference<DifyKnowledgeRetrievalPort.RetrievalRequest> captured = new AtomicReference<>();
        DifyNodeResult result = run(new KnowledgeNode(request -> {
            captured.set(request);
            return records();
        }), "{\"dataset_ids\":[\"7\"]}");
        assertEquals(DifyNodeResult.Status.SUCCEEDED, result.status());
        assertNull(captured.get(), "查询词为空时不应调用检索端口");
        assertEquals(0, result.outputs().path("count").asInt());
        assertEquals("", result.outputs().path("text").asText());
        assertEquals(0, result.outputs().path("result").size());
    }

    private DifyNodeResult run(DifyNode node, String dataJson) throws Exception {
        JsonNode data = objectMapper.readTree(dataJson);
        return node.execute(new DifyNodeContext("k1", node.type(), data, pool, 1L, null, null, 42L));
    }

    private static DifyKnowledgeRetrievalPort.RetrievalResult records() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("title", "架构说明");
        row.put("snippet", "答案片段");
        row.put("score", 0.9d);
        return new DifyKnowledgeRetrievalPort.RetrievalResult(List.of(row));
    }
}
