package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批详情，含待审产物正文、运行状态与审批信息；代码来源：AI生成

import java.time.LocalDateTime;

/** 审批详情：审批人在弹框中阅读待审产物并据此决策。 */
public record DifyApprovalDetail(
        String pauseId,
        String runId,
        String workflowId,
        String workflowName,
        String nodeId,
        String nodeTitle,
        String approver,
        String status,
        String decision,
        String decidedBy,
        String comment,
        /** 待审产物正文（格式化 JSON 或文本）。 */
        String materialText,
        /** 当前 run 状态，便于区分待审批/已结算。 */
        String runState,
        LocalDateTime pausedAt,
        LocalDateTime resumedAt) {
}
