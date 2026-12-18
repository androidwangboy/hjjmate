package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：定义工作流运行记录列表摘要，供卡片运行记录查询展示；代码来源：AI生成

import java.time.LocalDateTime;

/** 运行记录列表项；完整节点轨迹仍通过 getRun 查询。 */
public record DifyWorkflowRunSummary(
        Long runId,
        String runType,
        String state,
        String createdBy,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        Long elapsedMs,
        String mode,
        String errorMessage,
        // 修改人:祝奔；时间：2026-12-15T04:30:00.000Z；修改原因/内容：运行摘要携带待审批人，供运行记录展示"待 xxx 审批"；代码来源：AI生成
        String approver) {
}
