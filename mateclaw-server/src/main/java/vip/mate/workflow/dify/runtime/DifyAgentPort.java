package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-11T01:46:00.411Z；修改原因/内容：新增 Dify 专家节点调用端口，隔离 AgentService 并有界返回流式聚合结果；代码来源：AI生成

import java.util.Map;

/**
 * Dify 专家节点调用端口。生产实现从专家流式响应聚合终值；单测可直接打桩。
 */
public interface DifyAgentPort {

    /** 聚合后的专家回复：正文、思考过程与可选的 token/模型统计。 */
    record AgentReply(String text, String thinking, Map<String, Object> usage) {
    }

    /**
     * 调用指定专家。conversationId 由节点为每次执行单独生成，避免复用用户对话历史。
     */
    AgentReply chat(long agentId, String prompt, String conversationId, Long workspaceId);
}
