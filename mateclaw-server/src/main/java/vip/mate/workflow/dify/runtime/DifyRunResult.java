package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步定义图运行结果与节点记录集合；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T04:28:08.851Z；修改原因/内容：第11步增加失败节点 id 以支持从失败点重跑；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/** 图运行结果：状态、最终输出、执行轨迹与被跳过的节点。 */
public record DifyRunResult(
        String state,
        JsonNode outputs,
        String errorMessage,
        List<DifyNodeExecutionRecord> nodeExecutions,
        List<String> executedNodeIds,
        List<String> skippedNodeIds,
        String failedNodeId) {

    public DifyRunResult(String state, JsonNode outputs, String errorMessage,
                         List<DifyNodeExecutionRecord> nodeExecutions,
                         List<String> executedNodeIds, List<String> skippedNodeIds) {
        this(state, outputs, errorMessage, nodeExecutions, executedNodeIds, skippedNodeIds, null);
    }

    public boolean succeeded() {
        return "COMPLETED".equals(state);
    }
}
