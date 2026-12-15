package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批决策请求，携带凭证、决策与备注；代码来源：AI生成

/** 审批决策请求：decision 取 APPROVE / REJECT。 */
public record DifyApprovalRequest(String pauseToken, String decision, String comment) {
}
