package vip.mate.workflow.dify.model;

// 修改人:祝奔；时间：2026-12-09T04:29:28.588Z；修改原因/内容：第11步定义运行上下文快照，供失败点重跑使用；代码来源：AI生成

/** 运行快照：归一化图、初始输入与失败节点 id，存于 PayloadStore。 */
public record DifyRunContext(String graphJson, String inputsJson, String failedNodeId) {
}
