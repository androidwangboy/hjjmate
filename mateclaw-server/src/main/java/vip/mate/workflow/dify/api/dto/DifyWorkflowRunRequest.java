package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步定义 Dify 运行请求 DTO；代码来源：AI生成

import lombok.Data;

/** 运行请求；advanced-chat 必须传 conversationId 以复用会话变量。 */
@Data
public class DifyWorkflowRunRequest {

    /** 初始输入 JSON，映射 sys.query 等系统变量。 */
    private String inputsJson;

    private String conversationId;
}
