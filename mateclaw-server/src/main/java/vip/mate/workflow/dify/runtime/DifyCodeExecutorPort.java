package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步定义 Code 节点执行端口，便于后续替换独立沙箱；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;

/** Code 节点执行端口；默认实现复用 SkillScriptExecutionService，后续可替换为独立沙箱。 */
public interface DifyCodeExecutorPort {

    JsonNode execute(String language, String code, JsonNode inputs, long timeoutSeconds);
}
