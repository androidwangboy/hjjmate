package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-09T06:10:54.243Z；修改原因/内容：新增 Dify 工作流元数据/复制命名请求 DTO；代码来源：AI生成

import lombok.Data;

/** 编辑名称描述，或为复制出的工作流指定新名称。 */
@Data
public class DifyWorkflowMetaRequest {

    private String name;

    private String description;

    // 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：元数据编辑请求支持图标字段；代码来源：AI生成
    private String icon;
}
