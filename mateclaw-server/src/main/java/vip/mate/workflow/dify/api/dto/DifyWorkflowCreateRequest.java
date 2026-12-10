package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-09T06:10:54.243Z；修改原因/内容：新增 Dify 工作流创建请求 DTO；代码来源：AI生成

import lombok.Data;

/** 从列表页创建一个空白 Dify 工作流。 */
@Data
public class DifyWorkflowCreateRequest {

    private String name;

    private String description;

    /** workflow / advanced-chat，缺省为 workflow。 */
    private String mode;
}
