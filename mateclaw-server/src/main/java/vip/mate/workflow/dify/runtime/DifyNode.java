package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步定义节点 SPI；代码来源：AI生成

/** Dify 节点执行接口，引擎通过 Registry 按 type 查找。 */
public interface DifyNode {

    String type();

    DifyNodeExecutionType executionType();

    DifyNodeResult execute(DifyNodeContext context);
}
