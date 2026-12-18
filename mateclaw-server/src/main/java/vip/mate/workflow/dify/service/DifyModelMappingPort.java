package vip.mate.workflow.dify.service;

// 修改人:祝奔；时间：2026-12-09T02:06:19.635Z；修改原因/内容：第3步定义 Dify 模型解析端口，供导入器与 LLM 节点共用；代码来源：AI生成

import java.util.Optional;

/** 把 Dify DSL 中的 provider/model 解析为本工作区的 providerId + modelId。 */
public interface DifyModelMappingPort {

    Optional<ResolvedModel> resolve(long workspaceId, String difyProvider, String difyModel);

    record ResolvedModel(String providerId, Long modelId) {
    }
}
