package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T03:17:54.448Z；修改原因/内容：第8步定义知识检索端口占位，首版不纳入实现；代码来源：AI生成

import java.util.List;
import java.util.Map;

/**
 * knowledge-retrieval 节点二期适配端口。首版导入该类节点时直接报错，不注册节点实现。
 * 二期实现时不复制 Dify 向量库栈，改为对接本项目知识库/Wiki/Skill knowledge 能力。
 */
public interface DifyKnowledgeRetrievalPort {

    record RetrievalRequest(String query, List<String> datasetRefs, int topK, Double scoreThreshold) {
    }

    record RetrievalResult(List<Map<String, Object>> records) {
    }

    RetrievalResult retrieve(RetrievalRequest request);
}
