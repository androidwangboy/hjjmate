package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步定义节点执行上下文；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:00:35.825Z；修改原因/内容：第7步增加 workspaceId 以解析工作区模型映射；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：增加事件回调与发起人信息，供节点广播增量并对齐专家对话的 ChatOrigin；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import vip.mate.workflow.dify.stream.DifyNodeEventSink;

/** 传递给节点的执行上下文：节点 data、变量池、运行标识、迭代下标与事件回调。 */
public record DifyNodeContext(
        String nodeId,
        String nodeType,
        JsonNode nodeData,
        DifyVariablePool variablePool,
        Long runId,
        String conversationId,
        Integer iterationIndex,
        Long workspaceId,
        DifyNodeEventSink sink,
        String username,
        String baseUrl) {

    public DifyNodeContext(String nodeId, String nodeType, JsonNode nodeData, DifyVariablePool variablePool,
                           Long runId, String conversationId, Integer iterationIndex) {
        this(nodeId, nodeType, nodeData, variablePool, runId, conversationId, iterationIndex,
                null, DifyNodeEventSink.NOOP, null, null);
    }

    public DifyNodeContext(String nodeId, String nodeType, JsonNode nodeData, DifyVariablePool variablePool,
                           Long runId, String conversationId, Integer iterationIndex, Long workspaceId) {
        this(nodeId, nodeType, nodeData, variablePool, runId, conversationId, iterationIndex,
                workspaceId, DifyNodeEventSink.NOOP, null, null);
    }

    public DifyNodeContext {
        if (sink == null) {
            sink = DifyNodeEventSink.NOOP;
        }
    }
}
