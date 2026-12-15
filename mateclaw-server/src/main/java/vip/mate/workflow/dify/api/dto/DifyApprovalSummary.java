package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批待办列表摘要，供分页展示；代码来源：AI生成

import java.time.LocalDateTime;

/** 审批待办摘要。Snowflake id 由全局序列化为字符串，前端避免 Number 精度丢失。 */
public record DifyApprovalSummary(
        String pauseId,
        String runId,
        String workflowId,
        String workflowName,
        String nodeId,
        String nodeTitle,
        String approver,
        String status,
        String decision,
        String createdBy,
        LocalDateTime pausedAt,
        LocalDateTime resumedAt) {
}
