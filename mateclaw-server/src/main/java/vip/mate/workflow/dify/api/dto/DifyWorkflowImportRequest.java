package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步定义 Dify DSL 导入请求 DTO；代码来源：AI生成

import lombok.Data;

/** 原始 Dify DSL 导入请求；第 3 步导入器负责解析与归一化。 */
@Data
public class DifyWorkflowImportRequest {

    /** Dify 原始 YAML，禁止要求用户手工改造。 */
    private String yaml;

    /** 可选，未指定时使用 DSL 中的 app.name。 */
    private String name;
}
