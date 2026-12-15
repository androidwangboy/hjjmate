package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批节点向引擎声明的暂停请求，携带凭证、审批人、产物与超时；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;

/**
 * HumanNode 通过 PAUSED 结果携带的暂停元数据。引擎不解释业务含义，仅将其写入暂停行与产物快照，
 * 审批结算时再由服务层据此回填变量池并续跑。
 */
public record DifyPauseRequest(
        String pauseToken,
        String approver,
        String nodeTitle,
        JsonNode material,
        Integer timeoutSecs) {
}
