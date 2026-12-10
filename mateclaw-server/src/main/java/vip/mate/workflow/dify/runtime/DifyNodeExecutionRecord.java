package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步定义节点执行记录；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;

/** 单次节点执行记录，可由调用方持久化到 mate_dify_node_execution。 */
public record DifyNodeExecutionRecord(
        String nodeId,
        String nodeType,
        String status,
        JsonNode outputs,
        String errorMessage,
        long elapsedMs,
        Integer iterationIndex,
        int retryCount) {
}
