package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：实现人工审批节点：挂起运行、快照待审产物并广播审批事件；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.DifyPauseRequest;
import vip.mate.workflow.dify.runtime.DifyRunStates;
import vip.mate.workflow.dify.runtime.DifySegment;
// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：审批事件名统一走常量；代码来源：AI生成
import vip.mate.workflow.dify.stream.DifyStreamEventNames;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 人工审批（human）节点：读取 material_selector 指定的上游产物，返回 PAUSED 让引擎挂起，
 * 并广播 approval_required 事件通知前端。审批结算后由 DifyApprovalService 恢复运行，
 * 本节点按注入变量读取决策并通过 BRANCH handle 路由到 approve / reject 分支。
 *
 * <p>恢复时注入变量键：{@code rf_decision / rf_comment / rf_decided_by / rf_material}。
 */
public class HumanNode implements DifyNode {

    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：恢复运行时的决策注入键；代码来源：AI生成
    public static final String RF_DECISION = "rf_decision";
    public static final String RF_COMMENT = "rf_comment";
    public static final String RF_DECIDED_BY = "rf_decided_by";
    public static final String RF_MATERIAL = "rf_material";

    @Override
    public String type() {
        return "human";
    }

    @Override
    public DifyNodeExecutionType executionType() {
        // 分支节点：审批结算后由 selectedHandle 决定走 approve / reject。
        return DifyNodeExecutionType.BRANCH;
    }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        JsonNode data = context.nodeData();
        String nodeId = context.nodeId();

        // 恢复路径：服务层已注入审批决策，直接输出产物并按决策选分支，不再挂起。
        DifySegment injected = context.variablePool().get(List.of(nodeId, RF_DECISION));
        String decision = injected == null || injected.value() == null ? "" : injected.text();
        if (!decision.isBlank()) {
            return resumeWithDecision(context, decision);
        }

        JsonNode material = readMaterial(context, data.path("material_selector"));
        ObjectNode outputs = context.variablePool().objectNode();
        outputs.set("material", material);
        outputs.put("material_text", DifySegment.of(material).text());

        String approver = data.path("approver").asText("");
        String title = data.path("title").asText(nodeId);
        Integer timeoutSecs = data.hasNonNull("timeout_secs") ? data.path("timeout_secs").asInt() : null;
        String pauseToken = UUID.randomUUID().toString();
        DifyPauseRequest request = new DifyPauseRequest(pauseToken, approver, title, material, timeoutSecs);

        // SSE 广播待审批事件，便于当前在线的发起人即时感知。
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("pauseToken", pauseToken);
        event.put("nodeId", nodeId);
        event.put("title", title);
        event.put("approver", approver);
        context.sink().event(nodeId, DifyStreamEventNames.APPROVAL_REQUIRED, event);

        return DifyNodeResult.paused(outputs, request);
    }

    private DifyNodeResult resumeWithDecision(DifyNodeContext context, String decision) {
        String nodeId = context.nodeId();
        DifySegment materialSegment = context.variablePool().get(List.of(nodeId, RF_MATERIAL));
        if (materialSegment == null) {
            materialSegment = context.variablePool().get(List.of(nodeId, "material"));
        }
        ObjectNode outputs = context.variablePool().objectNode();
        if (materialSegment != null && materialSegment.value() != null) {
            outputs.set("material", materialSegment.value().deepCopy());
        }
        outputs.put("decision", decision);
        DifySegment comment = context.variablePool().get(List.of(nodeId, RF_COMMENT));
        DifySegment decidedBy = context.variablePool().get(List.of(nodeId, RF_DECIDED_BY));
        if (comment != null) {
            outputs.put("comment", comment.value() == null ? "" : comment.text());
        }
        if (decidedBy != null) {
            outputs.put("decided_by", decidedBy.value() == null ? "" : decidedBy.text());
        }
        String handle = DifyRunStates.PAUSE_APPROVED.equals(decision)
                ? DifyRunStates.HANDLE_APPROVE : DifyRunStates.HANDLE_REJECT;
        return DifyNodeResult.success(outputs, handle);
    }

    private JsonNode readMaterial(DifyNodeContext context, JsonNode selector) {
        if (selector != null && selector.isArray() && selector.size() >= 2) {
            List<String> parts = new ArrayList<>();
            selector.forEach(part -> parts.add(part.asText()));
            DifySegment segment = context.variablePool().get(parts);
            if (segment != null && segment.value() != null) {
                return segment.value().deepCopy();
            }
        }
        // 未配置 selector 时回退为整个变量池快照，保证审批人始终有内容可读。
        return context.variablePool().snapshot();
    }
}
