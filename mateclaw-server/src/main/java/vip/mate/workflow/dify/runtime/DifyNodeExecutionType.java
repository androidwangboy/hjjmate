package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步定义 Dify 节点执行类型；代码来源：AI生成

/** 与 Dify NodeExecutionType 对齐的执行分类。 */
public enum DifyNodeExecutionType {
    EXECUTABLE,
    RESPONSE,
    BRANCH,
    CONTAINER
}
