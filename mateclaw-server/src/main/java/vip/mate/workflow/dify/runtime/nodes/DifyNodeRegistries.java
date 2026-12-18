package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:45:24.817Z；修改原因/内容：第6步提供首版全部通用节点的默认注册表；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:01:39.734Z；修改原因/内容：第7步注册 LLM/HTTP/Code 能力节点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:27:01.743Z；修改原因/内容：第9步注册 iteration/iteration-start 节点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T01:46:58.991Z；修改原因/内容：注册 agent 专家节点并注入专家调用端口；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：注册表注入知识检索端口并注册 knowledge-retrieval 节点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：注册表注入 MCP 调用端口并注册 mcp 节点；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import vip.mate.workflow.dify.runtime.DifyAgentPort;
import vip.mate.workflow.dify.runtime.DifyCodeExecutorPort;
import vip.mate.workflow.dify.runtime.DifyGraphConfig;
import vip.mate.workflow.dify.runtime.DifyHttpPort;
import vip.mate.workflow.dify.runtime.DifyKnowledgeRetrievalPort;
import vip.mate.workflow.dify.runtime.DifyLlmPort;
import vip.mate.workflow.dify.runtime.DifyMcpPort;
import vip.mate.workflow.dify.service.DifyModelMappingPort;
import vip.mate.workflow.dify.runtime.DifyNodeRegistry;

/** 首版通用节点注册表；tool / knowledge / iteration 由后续步骤补充。 */
public final class DifyNodeRegistries {

    private DifyNodeRegistries() {
    }

    public static DifyNodeRegistry defaults() {
        DifyNodeRegistry registry = new DifyNodeRegistry();
        registry.register(new StartNode());
        registry.register(new EndNode());
        registry.register(new AnswerNode());
        registry.register(new IfElseNode());
        registry.register(new TemplateTransformNode());
        registry.register(new VariableAggregatorNode());
        registry.register(new VariableAssignerNode("assigner"));
        registry.register(new VariableAssignerNode("variable-assigner"));
        registry.register(new ListOperatorNode());
        // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：注册人工审批节点，供画布新建与断点续跑使用；代码来源：AI生成
        registry.register(new HumanNode());
        return registry;
    }

    /** 兼容旧调用方：未提供 MCP 端口时仍注册 mcp 节点，执行阶段会给出端口未配置诊断。 */
    public static DifyNodeRegistry full(DifyLlmPort llmPort, DifyModelMappingPort mappingPort,
                                        DifyHttpPort httpPort, DifyCodeExecutorPort codeExecutorPort,
                                        DifyAgentPort agentPort,
                                        DifyKnowledgeRetrievalPort knowledgeRetrievalPort) {
        return full(llmPort, mappingPort, httpPort, codeExecutorPort, agentPort, knowledgeRetrievalPort, null);
    }

    /** 全量注册表：纯通用节点 + 通用能力节点（含 MCP 节点）。 */
    public static DifyNodeRegistry full(DifyLlmPort llmPort, DifyModelMappingPort mappingPort,
                                        DifyHttpPort httpPort, DifyCodeExecutorPort codeExecutorPort,
                                        DifyAgentPort agentPort,
                                        DifyKnowledgeRetrievalPort knowledgeRetrievalPort,
                                        DifyMcpPort mcpPort) {
        DifyNodeRegistry registry = defaults();
        registry.register(new LlmNode(llmPort, mappingPort));
        registry.register(new QuestionClassifierNode(llmPort, mappingPort));
        registry.register(new ParameterExtractorNode(llmPort, mappingPort));
        registry.register(new HttpRequestNode(httpPort));
        registry.register(new CodeNode(codeExecutorPort));
        registry.register(new AgentNode(agentPort));
        registry.register(new KnowledgeNode(knowledgeRetrievalPort));
        registry.register(new McpNode(mcpPort));
        return registry;
    }

    /** 包含迭代节点的注册表；迭代节点需要完整图以提取 parentId 子图。 */
    public static DifyNodeRegistry withIteration(DifyNodeRegistry base, JsonNode fullGraph, DifyGraphConfig config) {
        IterationNode iteration = new IterationNode(fullGraph, config);
        base.register(iteration);
        base.register(new IterationStartNode());
        iteration.configure(base);
        return base;
    }
}
