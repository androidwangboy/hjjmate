package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：定义 Dify 工作流发布结果，返回新修订号与发布审计信息；代码来源：AI生成

import java.time.LocalDateTime;

/** 发布成功后的修订摘要，供前端刷新状态与展示。 */
public record DifyPublishResult(
        Long workflowId,
        Integer revision,
        LocalDateTime publishTime,
        Long publishedBy) {
}
