package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T03:17:54.448Z；修改原因/内容：第8步定义知识检索端口占位，首版不纳入实现；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：知识检索端口补齐工作区与检索模式参数，对接本项目知识库能力；代码来源：AI生成

import java.util.List;
import java.util.Map;

/**
 * knowledge-retrieval 节点检索端口：不复制 Dify 向量库栈，直接对接本项目知识库/Wiki 能力。
 */
public interface DifyKnowledgeRetrievalPort {

    /** datasetRefs 为本项目知识库 id 字符串集合，mode 取 keyword/semantic/hybrid。 */
    record RetrievalRequest(String query, List<String> datasetRefs, String mode,
                            int topK, Double scoreThreshold, Long workspaceId) {
    }

    record RetrievalResult(List<Map<String, Object>> records) {
    }

    RetrievalResult retrieve(RetrievalRequest request);
}
