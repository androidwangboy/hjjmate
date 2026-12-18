package vip.mate.workflow.dify.api.dto;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步定义 Dify 模型映射配置请求 DTO；代码来源：AI生成

import lombok.Data;

/** Dify provider/model 到本项目 providerId/modelId 的映射配置。 */
@Data
public class DifyModelMappingRequest {

    private String difyProvider;

    private String difyModel;

    private String providerId;

    private Long modelId;

    private Integer priority;
}
