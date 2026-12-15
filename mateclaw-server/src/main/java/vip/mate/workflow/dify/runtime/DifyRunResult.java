package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步定义图运行结果与节点记录集合；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T04:28:08.851Z；修改原因/内容：第11步增加失败节点 id 以支持从失败点重跑；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：增加暂停请求与引擎断点，支持人工审批挂起后续跑；代码来源：AI生成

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
        String failedNodeId,
        DifyPauseRequest pauseRequest,
        DifyEngineSnapshot engineSnapshot) {

    public DifyRunResult(String state, JsonNode outputs, String errorMessage,
                         List<DifyNodeExecutionRecord> nodeExecutions,
                         List<String> executedNodeIds, List<String> skippedNodeIds) {
        this(state, outputs, errorMessage, nodeExecutions, executedNodeIds, skippedNodeIds, null, null, null);
    }

    public DifyRunResult(String state, JsonNode outputs, String errorMessage,
                         List<DifyNodeExecutionRecord> nodeExecutions,
                         List<String> executedNodeIds, List<String> skippedNodeIds, String failedNodeId) {
        this(state, outputs, errorMessage, nodeExecutions, executedNodeIds, skippedNodeIds, failedNodeId, null, null);
    }

    public boolean succeeded() {
        return DifyRunStates.COMPLETED.equals(state);
    }

    public boolean paused() {
        return DifyRunStates.WAITING_APPROVAL.equals(state);
    }
}
