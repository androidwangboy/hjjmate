package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：增加发布版本历史摘要 DTO，供版本历史抽屉分页展示；代码来源：AI生成

import java.time.LocalDateTime;

/** 发布版本历史列表项；完整图数据通过详情端点单独获取。 */
public record DifyWorkflowRevisionSummary(
        Long revisionId,
        Integer revision,
        LocalDateTime publishTime,
        Long publishedBy,
        String publishedNote,
        Boolean current) {
}
