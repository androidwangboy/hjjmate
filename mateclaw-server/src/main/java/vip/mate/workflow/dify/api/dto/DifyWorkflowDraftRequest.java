package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步定义 Dify 草稿保存请求 DTO；代码来源：AI生成

import lombok.Data;

/** 前端画布保存的草稿；graphJson 为归一化后的图 JSON。 */
@Data
public class DifyWorkflowDraftRequest {

    private String graphJson;

    /** 原始导入版本，仅用于审计；导出统一为 0.6.0。 */
    private String importedDslVersion;
}
