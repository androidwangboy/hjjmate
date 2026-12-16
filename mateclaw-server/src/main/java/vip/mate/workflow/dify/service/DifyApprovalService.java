package vip.mate.workflow.dify.service;

// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：实现人工审批收件箱（分页/日期/倒序）、详情读取与幂等决策，并从引擎断点续跑；代码来源：AI生成

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vip.mate.workflow.dify.api.dto.DifyApprovalDetail;
import vip.mate.workflow.dify.api.dto.DifyApprovalRequest;
import vip.mate.workflow.dify.api.dto.DifyApprovalSummary;
import vip.mate.workflow.dify.api.dto.DifyRunExecutionResponse;
import vip.mate.workflow.dify.model.DifyNodeExecutionEntity;
import vip.mate.workflow.dify.model.DifyRunContext;
import vip.mate.workflow.dify.model.DifyPauseStateEntity;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.model.DifyWorkflowRunEntity;
import vip.mate.workflow.dify.repository.DifyNodeExecutionMapper;
import vip.mate.workflow.dify.repository.DifyPauseStateMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRunMapper;
import vip.mate.workflow.dify.runtime.*;
import vip.mate.workflow.dify.runtime.nodes.DifyNodeRegistries;
import vip.mate.workflow.dify.runtime.nodes.HumanNode;
import vip.mate.workflow.dify.stream.DifyNodeEventSink;
import vip.mate.workflow.runtime.PayloadStore;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Dify 人工审批：待办列表、详情与幂等结算；结算成功后从持久化的引擎断点续跑原运行。 */
@Service
@RequiredArgsConstructor
public class DifyApprovalService {

    private final DifyPauseStateMapper pauseMapper;
    private final DifyWorkflowRunMapper runMapper;
    private final DifyWorkflowMapper workflowMapper;
    private final DifyNodeExecutionMapper nodeExecutionMapper;
    private final PayloadStore payloadStore;
    private final ObjectMapper objectMapper;
    private final PlatformTransactionManager transactionManager;
    private final DifyWorkflowService workflowService;
    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：续跑需重建含真实端口的注册表，保证下游专家/知识检索等节点可执行；代码来源：AI生成
    private final vip.mate.workflow.dify.runtime.DifyLlmPort llmPort;
    private final vip.mate.workflow.dify.runtime.DifyHttpPort httpPort;
    private final vip.mate.workflow.dify.runtime.DifyCodeExecutorPort codeExecutorPort;
    private final DifyModelMappingPort modelMappingPort;
    private final vip.mate.workflow.dify.runtime.DifyAgentPort agentPort;
    private final vip.mate.workflow.dify.runtime.DifyKnowledgeRetrievalPort knowledgeRetrievalPort;
    private final vip.mate.workflow.dify.runtime.DifyMcpPort mcpPort;

    private TransactionTemplate transactionTemplate() {
        return new TransactionTemplate(transactionManager);
    }

    // 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：审批决策结算上下文，供请求线程快速落库后交给后台线程续跑并推送 SSE；代码来源：AI生成
    /**
     * 审批决策的快速结算结果。请求线程只做校验与 CAS 落库，耗时的断点续跑由调用方
     * 在后台线程通过 {@link #resume(DifyDecisionContext, DifyNodeEventSink)} 执行。
     */
    public record DifyDecisionContext(long workspaceId, long runId, long workflowId, long pauseId,
                                      String username, String comment, String decision,
                                      DifyWorkflowRunEntity run, DifyPauseStateEntity pause, boolean settled) {
    }

    /** 待当前用户审批的分页列表；status 为空表示仅 PENDING，否则按指定状态过滤。默认倒序。 */
    public IPage<DifyApprovalSummary> listInbox(long workspaceId, String username, String status,
                                                 LocalDate startDate, LocalDate endDate, int page, int size) {
        String effectiveStatus = status == null || status.isBlank() ? DifyRunStates.PAUSE_PENDING : status;
        LambdaQueryWrapper<DifyPauseStateEntity> query = new LambdaQueryWrapper<DifyPauseStateEntity>()
                .eq(DifyPauseStateEntity::getWorkspaceId, workspaceId)
                .eq(DifyPauseStateEntity::getStatus, effectiveStatus)
                .and(w -> w.isNull(DifyPauseStateEntity::getApprover)
                        .or().eq(DifyPauseStateEntity::getApprover, "")
                        .or().eq(DifyPauseStateEntity::getApprover, username))
                .ge(startDate != null, DifyPauseStateEntity::getPausedAt,
                        startDate == null ? null : startDate.atStartOfDay())
                .lt(endDate != null, DifyPauseStateEntity::getPausedAt,
                        endDate == null ? null : endDate.plusDays(1).atStartOfDay())
                .orderByDesc(DifyPauseStateEntity::getPausedAt)
                .orderByDesc(DifyPauseStateEntity::getId);
        Page<DifyPauseStateEntity> pageable = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        return pauseMapper.selectPage(pageable, query).convert(this::toSummary);
    }

    private DifyApprovalSummary toSummary(DifyPauseStateEntity pause) {
        DifyWorkflowRunEntity run = runMapper.selectById(pause.getRunId());
        DifyWorkflowEntity workflow = run == null ? null : workflowMapper.selectById(run.getWorkflowId());
        return new DifyApprovalSummary(
                String.valueOf(pause.getId()), String.valueOf(pause.getRunId()),
                workflow == null ? null : String.valueOf(workflow.getId()),
                workflow == null ? null : workflow.getName(),
                pause.getNodeId(), pause.getNodeTitle(), pause.getApprover(),
                pause.getStatus(), pause.getDecision(), run == null ? null : run.getCreatedBy(),
                pause.getPausedAt(), pause.getResumedAt());
    }

    /** 审批详情，含待审产物正文；按工作区隔离。 */
    public DifyApprovalDetail getDetail(long workspaceId, String username, long pauseId) {
        DifyPauseStateEntity pause = requirePause(workspaceId, pauseId);
        DifyWorkflowRunEntity run = runMapper.selectById(pause.getRunId());
        DifyWorkflowEntity workflow = run == null ? null : workflowMapper.selectById(run.getWorkflowId());
        // 修改人:祝奔；时间：2026-12-15T06:40:00.000Z；修改原因/内容：按产物类型分流：文本节点解包为原文供 markdown 渲染，对象/数组走格式化 JSON；代码来源：AI生成
        String material = pause.getProductRef() == null ? "" : payloadStore.readString(pause.getProductRef());
        MaterialView view = describeMaterial(material);
        return new DifyApprovalDetail(
                String.valueOf(pause.getId()), String.valueOf(pause.getRunId()),
                workflow == null ? null : String.valueOf(workflow.getId()),
                workflow == null ? null : workflow.getName(),
                pause.getNodeId(), pause.getNodeTitle(), pause.getApprover(),
                pause.getStatus(), pause.getDecision(), pause.getDecidedBy(), pause.getComment(),
                view.text(), view.kind(), run == null ? null : run.getState(),
                pause.getPausedAt(), pause.getResumedAt());
    }

    // 修改人:祝奔；时间：2026-12-15T06:40:00.000Z；修改原因/内容：产物视图记录类型与展示文本；代码来源：AI生成
    private record MaterialView(String text, String kind) {
    }

    /** 解析 PayloadStore 中的产物：JSON 字符串节点解包为文本；对象/数组格式化为 JSON；无法解析时按纯文本处理。 */
    private MaterialView describeMaterial(String text) {
        if (text == null || text.isBlank()) {
            return new MaterialView("", "text");
        }
        try {
            JsonNode node = objectMapper.readTree(text);
            if (node.isTextual()) {
                // 文本型产物（专家 answer/text）被 storeJson 编码成 JSON 字符串，解包还原 markdown 原文。
                return new MaterialView(node.asText(), "text");
            }
            if (node.isObject() || node.isArray()) {
                return new MaterialView(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(node), "json");
            }
            // number/boolean/null 等标量按文本展示。
            return new MaterialView(node.isNull() ? "" : node.asText(), "text");
        } catch (Exception e) {
            // 非 JSON 的遗留产物直接按纯文本展示。
            return new MaterialView(text, "text");
        }
    }

    // 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：decide 只做快速结算并返回上下文，续跑拆到 resume；保持原 /decide 同步语义由控制器组合两阶段；代码来源：AI生成
    /** 快速结算审批：校验 + CAS 落库 + 清空 pauseRef，不执行耗时的图续跑。 */
    public DifyDecisionContext decide(long workspaceId, String username,
                                      long pauseId, DifyApprovalRequest request) {
        if (request == null || request.decision() == null) {
            throw new IllegalArgumentException("审批决策不能为空");
        }
        // 修改人:祝奔；时间：2026-12-15T04:20:00.000Z；修改原因/内容：兼容 APPROVE/APPROVED 与 REJECT/REJECTED 写法，归一化为内部规范值 APPROVED/REJECTED；代码来源：AI生成
        String decision = normalizeDecision(request.decision());
        if (decision == null) {
            throw new IllegalArgumentException("decision 必须为 APPROVE 或 REJECT");
        }
        DifyPauseStateEntity pause = requirePause(workspaceId, pauseId);
        if (request.pauseToken() != null && !request.pauseToken().isBlank()
                && !request.pauseToken().equals(pause.getPauseToken())) {
            throw new IllegalArgumentException("审批凭证不匹配");
        }
        if (!isApprover(pause, username)) {
            throw new IllegalStateException("当前用户无权审批该待办");
        }

        int affected = pauseMapper.update(new LambdaUpdateWrapper<DifyPauseStateEntity>()
                .eq(DifyPauseStateEntity::getId, pause.getId())
                .eq(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_PENDING)
                .set(DifyPauseStateEntity::getStatus, decision)
                .set(DifyPauseStateEntity::getDecision, decision)
                .set(DifyPauseStateEntity::getDecidedBy, username)
                .set(DifyPauseStateEntity::getComment, request.comment())
                .set(DifyPauseStateEntity::getResumedAt, LocalDateTime.now()));
        if (affected == 0) {
            // 同一暂停已被处理：返回结算态上下文，resume 直接读当前运行结果，不重复续跑。
            DifyPauseStateEntity settled = pauseMapper.selectById(pauseId);
            long runId = settled == null ? pause.getRunId() : settled.getRunId();
            DifyWorkflowRunEntity settledRun = runMapper.selectById(runId);
            return new DifyDecisionContext(workspaceId, runId,
                    settledRun == null ? 0L : settledRun.getWorkflowId(), pauseId,
                    username, request.comment(), decision, settledRun, settled, true);
        }

        DifyWorkflowRunEntity run = runMapper.selectById(pause.getRunId());
        if (run == null) {
            throw new IllegalStateException("审批对应的运行不存在");
        }
        runMapper.update(new LambdaUpdateWrapper<DifyWorkflowRunEntity>()
                .eq(DifyWorkflowRunEntity::getId, run.getId())
                .set(DifyWorkflowRunEntity::getPauseRef, null));

        return new DifyDecisionContext(workspaceId, run.getId(),
                run.getWorkflowId() == null ? 0L : run.getWorkflowId(), pauseId,
                username, request.comment(), decision, run, pause, false);
    }

    // 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：新增后台续跑入口，接受事件 sink 推送节点进度，异常时落运行失败态并抛给调用方发 SSE error；代码来源：AI生成
    /** 从审批断点续跑剩余图并落终态；sink 用于把节点执行进度广播给审批端。 */
    public DifyRunExecutionResponse resume(DifyDecisionContext ctx, DifyNodeEventSink sink) {
        if (ctx.settled() || ctx.run() == null) {
            return workflowService.getRun(ctx.workspaceId(), ctx.runId());
        }
        try {
            // 修改人:祝奔；时间：2026-12-15T06:12:40.538Z；修改原因/内容：驳回也走引擎断点续跑，让 HumanNode 按 reject handle 执行后续分支并记录节点轨迹；代码来源：AI生成
            resumeFromPause(ctx.workspaceId(), ctx.run(), ctx.pause(), ctx.username(),
                    ctx.comment(), ctx.decision(), sink);
        } catch (RuntimeException e) {
            // 续跑失败时把运行落为失败终态，避免停留在 WAITING_APPROVAL 再无后续。
            transactionTemplate().executeWithoutResult(status -> {
                DifyWorkflowRunEntity failed = runMapper.selectById(ctx.runId());
                if (failed != null) {
                    failed.setState(DifyRunStates.FAILED);
                    failed.setErrorMessage(e.getMessage());
                    failed.setPauseRef(null);
                    failed.setCompletedAt(LocalDateTime.now());
                    runMapper.updateById(failed);
                }
            });
            throw e;
        }
        return workflowService.getRun(ctx.workspaceId(), ctx.runId());
    }

    // 修改人:祝奔；时间：2026-12-15T04:20:00.000Z；修改原因/内容：审批决策归一化，兼容前端短写法与内部规范值；代码来源：AI生成
    /** 接受 approve/approved、reject/rejected（忽略大小写与空格），返回内部规范值；非法返回 null。 */
    private String normalizeDecision(String raw) {
        if (raw == null) {
            return null;
        }
        String token = raw.trim().toUpperCase();
        if ("APPROVE".equals(token) || DifyRunStates.PAUSE_APPROVED.equals(token)) {
            return DifyRunStates.PAUSE_APPROVED;
        }
        if ("REJECT".equals(token) || DifyRunStates.PAUSE_REJECTED.equals(token)) {
            return DifyRunStates.PAUSE_REJECTED;
        }
        return null;
    }

    private boolean isApprover(DifyPauseStateEntity pause, String username) {
        String approver = pause.getApprover();
        return approver == null || approver.isBlank() || approver.equals(username);
    }

    private DifyPauseStateEntity requirePause(long workspaceId, long pauseId) {
        DifyPauseStateEntity pause = pauseMapper.selectOne(new LambdaQueryWrapper<DifyPauseStateEntity>()
                .eq(DifyPauseStateEntity::getId, pauseId)
                .eq(DifyPauseStateEntity::getWorkspaceId, workspaceId));
        if (pause == null) {
            throw new IllegalArgumentException("审批记录不存在: " + pauseId);
        }
        return pause;
    }

    // 修改人:祝奔；时间：2026-12-15T06:12:40.538Z；修改原因/内容：驳回不再直接终结，统一由续跑方法按 reject handle 执行后续分支；代码来源：AI生成
    /**
     * 恢复引擎断点、注入审批决策与产物，续跑剩余图并落终态。
     * 通过时注入 APPROVED → HumanNode 选 approve handle；驳回时注入 REJECTED → 选 reject handle，
     * 后续分支节点照常执行并落节点轨迹；运行终态随续跑图结果而定。
     */
    // 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：续跑接受事件 sink 以广播节点进度，替代固定 NOOP；代码来源：AI生成
    private void resumeFromPause(long workspaceId, DifyWorkflowRunEntity run, DifyPauseStateEntity pause,
                                 String username, String comment, String decision, DifyNodeEventSink sink) {
        DifyRunContext context = payloadStore.readJson(run.getInputRef(), DifyRunContext.class);
        if (context == null || pause.getEngineStateRef() == null) {
            throw new IllegalStateException("审批断点快照缺失，无法续跑，请重新运行该工作流");
        }
        DifyEngineSnapshot snapshot;
        try {
            JsonNode tree = objectMapper.readTree(payloadStore.readString(pause.getEngineStateRef()));
            snapshot = objectMapper.treeToValue(tree, DifyEngineSnapshot.class);
        } catch (Exception e) {
            throw new IllegalStateException("审批断点快照解析失败，请重新运行该工作流", e);
        }
        if (snapshot == null) {
            throw new IllegalStateException("审批断点快照缺失，无法续跑，请重新运行该工作流");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(context.graphJson());
        } catch (Exception e) {
            throw new IllegalStateException("审批断点图快照解析失败", e);
        }
        JsonNode graph = root.path("workflow").path("graph");
        DifyGraphConfig config = DifyGraphConfig.defaults();
        // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：续跑使用真实端口注册表，避免下游专家节点拿到 null 端口；代码来源：AI生成
        DifyNodeRegistry registry = DifyNodeRegistries.withIteration(
                DifyNodeRegistries.full(llmPort, modelMappingPort, httpPort, codeExecutorPort,
                        agentPort, knowledgeRetrievalPort, mcpPort), graph, config);

        DifyVariablePool pool = new DifyVariablePool(objectMapper);
        pool.restore(snapshot.variables());
        String nodeId = snapshot.pausedNodeId();
        // 修改人:祝奔；时间：2026-12-15T06:12:40.538Z；修改原因/内容：按真实审批决策注入，驱动 HumanNode 走 approve/reject 分支；代码来源：AI生成
        pool.add(List.of(nodeId, HumanNode.RF_DECISION), decision);
        pool.add(List.of(nodeId, HumanNode.RF_DECIDED_BY), username);
        pool.add(List.of(nodeId, HumanNode.RF_COMMENT), comment == null ? "" : comment);
        if (pause.getProductRef() != null) {
            try {
                pool.add(List.of(nodeId, HumanNode.RF_MATERIAL),
                        objectMapper.readTree(payloadStore.readString(pause.getProductRef())));
            } catch (Exception ignored) {
                // 产物解析失败不影响审批判定，仅下游拿不到 material 变量。
            }
        }

        DifyGraphEngine engine = new DifyGraphEngine(graph, registry, pool, objectMapper, config,
                run.getId(), run.getConversationId(), workspaceId,
                sink == null ? DifyNodeEventSink.NOOP : sink, username, null, snapshot);
        DifyRunResult result = engine.run();

        // 断点恢复只落本轮新产生的节点记录，历史记录已持久化。
        transactionTemplate().executeWithoutResult(status -> {
            for (DifyNodeExecutionRecord record : result.nodeExecutions()) {
                DifyNodeExecutionEntity entity = new DifyNodeExecutionEntity();
                entity.setRunId(run.getId());
                entity.setNodeId(record.nodeId());
                entity.setNodeType(record.nodeType());
                entity.setStatus(record.status());
                entity.setInputJson(record.inputs() == null ? null : record.inputs().toString());
                entity.setOutputJson(record.outputs() == null ? null : record.outputs().toString());
                entity.setErrorMessage(record.errorMessage());
                entity.setElapsedMs(record.elapsedMs());
                entity.setIterationIndex(record.iterationIndex());
                nodeExecutionMapper.insert(entity);
            }
            run.setState(result.succeeded() ? DifyRunStates.COMPLETED : DifyRunStates.FAILED);
            run.setErrorMessage(result.errorMessage());
            run.setOutputRef(payloadStore.storeJson(workspaceId, result.outputs()));
            run.setCompletedAt(LocalDateTime.now());
            runMapper.updateById(run);
        });
    }
}
