package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：定义图引擎断点快照，保存波次状态、边状态、变量池与已执行节点输出，供审批后续跑；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

/**
 * 图引擎断点快照。暂停时由引擎导出并持久化到 PayloadStore；续跑时由服务重建引擎并恢复这些字段。
 * 迭代子图内的节点禁止暂停，因此快照只需覆盖顶层图的调度状态。
 */
public record DifyEngineSnapshot(
        List<String> ready,
        List<String> processed,
        List<String> skipped,
        Map<String, String> edgeStates,
        JsonNode variables,
        JsonNode finalOutputs,
        String pausedNodeId) {
}
