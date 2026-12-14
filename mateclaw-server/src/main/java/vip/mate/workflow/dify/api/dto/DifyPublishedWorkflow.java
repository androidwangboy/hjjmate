package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：定义当前已发布工作流的只读快照，供前端查看线上版本；代码来源：AI生成

import java.time.LocalDateTime;

/** 当前生效的发布快照；从未发布时返回 null。 */
public record DifyPublishedWorkflow(
        Integer revision,
        String graphJson,
        Long publishedBy,
        LocalDateTime publishTime) {
}
