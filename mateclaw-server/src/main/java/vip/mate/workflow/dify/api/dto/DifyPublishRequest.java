package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：定义 Dify 工作流发布请求，携带可选发布说明；代码来源：AI生成

import lombok.Data;

/** 发布请求；note 可为空，仅用于修订审计。 */
@Data
public class DifyPublishRequest {

    private String note;
}
