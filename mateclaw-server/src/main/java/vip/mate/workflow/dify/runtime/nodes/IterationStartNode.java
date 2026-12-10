package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T03:24:55.891Z；修改原因/内容：第9步实现 iteration-start 子节点；代码来源：AI生成

import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;

/** iteration-start 节点：子图入口，不产生输出。 */
public class IterationStartNode implements DifyNode {

    @Override public String type() { return "iteration-start"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        return DifyNodeResult.success(context.variablePool().objectNode());
    }
}
