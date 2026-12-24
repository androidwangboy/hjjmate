package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步定义节点 SPI；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;

/** Dify 节点执行接口，引擎通过 Registry 按 type 查找。 */
public interface DifyNode {

    String type();

    DifyNodeExecutionType executionType();

    DifyNodeResult execute(DifyNodeContext context);

    // 修改人:祝奔；时间：2026-12-24T06:32:42.085Z；修改原因/内容：节点可选补充入参详情（如 LLM 渲染后的系统/用户提示词），写入执行记录 inputs；代码来源：AI生成
    /** 节点执行后补充到入参快照的可读详情；默认 null，不影响其他节点。 */
    default JsonNode inputDetails(DifyNodeContext context) {
        return null;
    }
}
