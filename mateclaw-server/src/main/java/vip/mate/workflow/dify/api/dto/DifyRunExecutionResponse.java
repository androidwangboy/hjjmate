package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-09T04:29:28.588Z；修改原因/内容：第11步定义运行/中止/重跑响应；代码来源：AI生成

import vip.mate.workflow.dify.model.DifyNodeExecutionEntity;

import java.util.List;

/** 运行摘要，携带失败节点 id 与节点轨迹，便于前端展示与重跑。 */
public record DifyRunExecutionResponse(
        Long runId,
        String state,
        String errorMessage,
        String failedNodeId,
        String outputJson,
        List<DifyNodeExecutionEntity> nodeExecutions) {
}
