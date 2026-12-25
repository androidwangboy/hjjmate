package vip.mate.workflow.dify.service;

// 修改人:祝奔；时间：2026-12-25T01:45:09.264Z；修改原因/内容：新增专家绑定工作流的动态工具回调，执行工作流并把节点/正文/审批事件桥接到对话 SSE；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.stereotype.Component;
import vip.mate.agent.context.ChatOrigin;
import vip.mate.channel.web.ChatStreamTracker;
import vip.mate.workflow.dify.api.dto.DifyRunExecutionResponse;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunRequest;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.model.DifyWorkflowRevisionEntity;
import vip.mate.workflow.dify.repository.DifyWorkflowMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRevisionMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRunMapper;
import vip.mate.workflow.dify.runtime.DifyRunStates;
import vip.mate.workflow.dify.stream.DifyNodeEventSink;
import vip.mate.workflow.dify.stream.DifyStreamEventNames;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 专家绑定工作流的动态工具回调工厂。
 *
 * <p>绑定关系为「一专家一工作流」，因此工具名固定 {@link #TOOL_NAME}，不存在多工作流选择顺序问题。
 * 回调执行时从 {@link ToolContext} 读取对话上下文，经 {@link DifyWorkflowService#prepareRun} +
 * {@link #executeStreamRun} 运行已发布快照，并通过自定义 {@link DifyNodeEventSink} 把节点与正文
 * 增量转发到当前对话的 SSE 流；若工作流在 {@code human} 节点暂停，补发
 * {@code tool_approval_requested} 事件，审批单 id 采用 {@code "dify:" + pauseId} 前缀，
 * 由对话的 {@code /approve}、{@code /deny} 命令结算并续跑。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BoundDifyWorkflowTool {

    /** 固定工具名：一个专家只绑定一个工作流。 */
    public static final String TOOL_NAME = "boundDifyWorkflowTool";
    /** Dify 审批单在对话 pendingApprovalId 中的前缀，用于区分原生工具审批。 */
    public static final String APPROVAL_ID_PREFIX = "dify:";
    /** 运行时调用链深度上限，防止绕过编译/绑定校验的历史数据造成死循环。 */
    private static final int MAX_CALL_DEPTH = 2;

    private final DifyWorkflowService workflowService;
    private final DifyWorkflowMapper workflowMapper;
    private final DifyWorkflowRevisionMapper revisionMapper;
    private final DifyWorkflowRunMapper runMapper;
    private final ChatStreamTracker streamTracker;
    private final ObjectMapper objectMapper;

    // 修改人:祝奔；时间：2026-12-25T02:45:00.000Z；修改原因/内容：注册动态工具名供技能依赖扫描识别；字段注入保持既有构造器兼容单测；代码来源：AI生成
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private vip.mate.tool.ToolRegistry toolRegistry;

    @jakarta.annotation.PostConstruct
    public void registerDynamicToolName() {
        if (toolRegistry != null) {
            toolRegistry.registerDynamicToolName(TOOL_NAME);
        }
    }

    // ThreadLocal 贯穿 工具→Dify 图→AgentNode→DefaultDifyAgentPort→AgentService 的同步调用链
    private static final ThreadLocal<Integer> CALL_DEPTH = ThreadLocal.withInitial(() -> 0);

    /** 为指定专家及其绑定的工作流构建 ToolCallback。 */
    public ToolCallback buildCallback(Long agentId, Long workflowId) {
        DifyWorkflowEntity wf = workflowMapper.selectById(workflowId);
        String wfName = wf != null && wf.getName() != null && !wf.getName().isBlank()
                ? wf.getName() : "工作流#" + workflowId;
        String wfDesc = wf != null && wf.getDescription() != null ? wf.getDescription() : "";
        String startVars = describeStartVariables(workflowId, wf);

        // 修改人:祝奔；时间：2026-12-25T07:31:03.302Z；修改原因/内容：审批引导改为点击审批栏，避免误导用户手动输入 /approve 导致 pendingApprovalId 缺失；代码来源：AI生成
        String description = "运行已绑定的 Dify 工作流「" + wfName + "」；"
                + (wfDesc.isBlank() ? "" : "说明：" + wfDesc + "；")
                + "参数 inputs_json 为 JSON 对象字符串，映射工作流开始节点输入变量"
                + (startVars.isBlank() ? "" : "（可用变量：" + startVars + "）")
                + "，如 {\"sys.query\":\"用户问题\"}。若工作流挂起等待人工审批，会弹出审批栏，请提示用户点击审批栏的「允许」或「拒绝」按钮，勿手动输入 /approve 或 /deny。";
        String inputSchema = """
                {"type":"object","properties":{"inputs_json":{"type":"string","description":"开始节点输入 JSON 字符串"}},"required":[]}
                """;

        return new ToolCallback() {
            @Override
            public org.springframework.ai.tool.definition.ToolDefinition getToolDefinition() {
                return DefaultToolDefinition.builder()
                        .name(TOOL_NAME)
                        .description(description)
                        .inputSchema(inputSchema)
                        .build();
            }

            @Override
            public org.springframework.ai.tool.metadata.ToolMetadata getToolMetadata() {
                return ToolCallback.super.getToolMetadata();
            }

            @Override
            public String call(String toolInput) {
                return call(toolInput, null);
            }

            @Override
            public String call(String toolInput, ToolContext toolContext) {
                int depth = CALL_DEPTH.get();
                if (depth >= MAX_CALL_DEPTH) {
                    return "[错误] 工作流调用层级已达上限（" + MAX_CALL_DEPTH + " 层），请直接处理任务。";
                }
                CALL_DEPTH.set(depth + 1);
                try {
                    return execute(workflowId, wfName, toolInput, toolContext);
                } finally {
                    CALL_DEPTH.remove();
                }
            }
        };
    }

    private String execute(long workflowId, String wfName, String toolInput, ToolContext toolContext) {
        ChatOrigin origin = ChatOrigin.from(toolContext);
        String resolvedConversationId = origin.conversationId();
        final String conversationId = (resolvedConversationId == null || resolvedConversationId.isBlank())
                ? "dify-bound-" + workflowId + "-" + System.currentTimeMillis()
                : resolvedConversationId;
        String username = origin.requesterId() != null && !origin.requesterId().isBlank()
                ? origin.requesterId() : "system";
        long workspaceId = origin.workspaceId() != null ? origin.workspaceId() : 1L;
        String baseUrl = origin.baseUrl();
        String inputsJson = normalizeInputs(toolInput);

        DifyWorkflowRunRequest req = new DifyWorkflowRunRequest();
        req.setInputsJson(inputsJson);
        req.setConversationId(conversationId);
        DifyRunExecutionResponse prepared = workflowService.prepareRun(workspaceId, workflowId, req);
        long runId = prepared.runId();

        // 把工作流节点/正文事件转发到当前对话的 SSE 流
        DifyNodeEventSink sink = new DifyNodeEventSink() {
            @Override
            public void nodeStart(String nodeId, String nodeType, String title) {
                broadcast(conversationId, DifyStreamEventNames.NODE_START,
                        Map.of("runId", runId, "nodeId", nodeId, "nodeType", nodeType, "title", title));
            }

            @Override
            public void nodeComplete(String nodeId, String nodeType, String status, long elapsedMs,
                                     String errorMessage) {
                broadcast(conversationId, DifyStreamEventNames.NODE_COMPLETE,
                        Map.of("runId", runId, "nodeId", nodeId, "nodeType", nodeType,
                                "status", status, "elapsedMs", elapsedMs, "errorMessage", errorMessage == null ? "" : errorMessage));
            }

            @Override
            public void contentDelta(String nodeId, String delta) {
                broadcast(conversationId, DifyStreamEventNames.CONTENT_DELTA, Map.of("delta", delta));
            }

            @Override
            public void thinkingDelta(String nodeId, String delta) {
                broadcast(conversationId, DifyStreamEventNames.THINKING_DELTA, Map.of("delta", delta));
            }

            @Override
            public void event(String nodeId, String eventType, Map<String, Object> data) {
                Map<String, Object> payload = new LinkedHashMap<>();
                if (data != null) payload.putAll(data);
                payload.put("runId", runId);
                payload.put("nodeId", nodeId);
                broadcast(conversationId, eventType, payload);
            }

            @Override
            public boolean isStopRequested() {
                return streamTracker.isStopRequested(conversationId);
            }
        };

        DifyRunExecutionResponse result = workflowService.executeStreamRun(
                workspaceId, runId, sink, username, baseUrl);

        if (DifyRunStates.WAITING_APPROVAL.equals(result.state())) {
            Long pauseId = resolvePauseId(runId);
            Map<String, Object> approvalEvent = new LinkedHashMap<>();
            approvalEvent.put("pendingId", pauseId == null ? null : APPROVAL_ID_PREFIX + pauseId);
            approvalEvent.put("toolName", wfName);
            approvalEvent.put("arguments", inputsJson);
            approvalEvent.put("reason", "工作流「" + wfName + "」等待人工审批");
            approvalEvent.put("runId", runId);
            broadcast(conversationId, "tool_approval_requested", approvalEvent);
            // 修改人:祝奔；时间：2026-12-25T07:31:03.302Z；修改原因/内容：审批引导改为点击审批栏，避免误导用户手动输入 /approve 导致 pendingApprovalId 缺失；代码来源：AI生成
            return "工作流「" + wfName + "」已挂起等待人工审批，审批单号 "
                    + (pauseId == null ? "(未知)" : APPROVAL_ID_PREFIX + pauseId)
                    + "。对话中已弹出审批栏，请提示用户点击审批栏的「允许」或「拒绝」按钮以继续或驳回，勿手动输入 /approve 或 /deny。";
        }
        if (DifyRunStates.FAILED.equals(result.state()) || DifyRunStates.ABORTED.equals(result.state())) {
            return "[工作流运行" + result.state() + "] " + (result.errorMessage() == null ? "" : result.errorMessage());
        }
        return result.outputJson() == null ? "（工作流无输出）" : result.outputJson();
    }

    private void broadcast(String conversationId, String eventName, Object data) {
        try {
            streamTracker.broadcastObject(conversationId, eventName, data);
        } catch (Exception e) {
            log.warn("绑定工作流桥接事件广播失败: conversationId={}, event={}, err={}",
                    conversationId, eventName, e.getMessage());
        }
    }

    private Long resolvePauseId(long runId) {
        var run = runMapper.selectById(runId);
        return run == null ? null : run.getPauseRef();
    }

    /** 解析工具入参：取 inputs_json 字段；若入参本身即 JSON 对象则原样作为 inputsJson。 */
    private String normalizeInputs(String toolInput) {
        if (toolInput == null || toolInput.isBlank()) return "{}";
        try {
            JsonNode node = objectMapper.readTree(toolInput);
            if (node.isObject() && node.has("inputs_json")) {
                JsonNode v = node.get("inputs_json");
                return v.isTextual() ? v.asText() : v.toString();
            }
            return node.toString();
        } catch (Exception e) {
            return toolInput;
        }
    }

    /** 读取工作流开始节点变量，用于工具描述提示 LLM 如何填写 inputs_json。 */
    private String describeStartVariables(long workflowId, DifyWorkflowEntity wf) {
        try {
            String graphJson = null;
            if (wf != null && wf.getLatestRevisionId() != null) {
                DifyWorkflowRevisionEntity revision = revisionMapper.selectById(wf.getLatestRevisionId());
                if (revision != null) graphJson = revision.getGraphJson();
            }
            if (graphJson == null || graphJson.isBlank()) graphJson = wf == null ? null : wf.getDraftJson();
            if (graphJson == null || graphJson.isBlank()) return "";
            JsonNode nodes = objectMapper.readTree(graphJson).path("workflow").path("graph").path("nodes");
            if (!nodes.isArray()) return "";
            StringBuilder sb = new StringBuilder();
            for (JsonNode node : nodes) {
                JsonNode data = node.path("data");
                if (!"start".equals(data.path("type").asText(""))) continue;
                JsonNode vars = data.path("variables");
                if (!vars.isArray()) continue;
                for (JsonNode v : vars) {
                    String name = v.path("variable").asText("");
                    String label = v.path("label").asText("");
                    if (!name.isBlank()) {
                        if (sb.length() > 0) sb.append("、");
                        sb.append(name).append(label.isBlank() ? "" : "(" + label + ")");
                    }
                }
            }
            return sb.toString();
        } catch (Exception e) {
            log.debug("解析工作流开始节点变量失败: workflowId={}, err={}", workflowId, e.getMessage());
            return "";
        }
    }
}
