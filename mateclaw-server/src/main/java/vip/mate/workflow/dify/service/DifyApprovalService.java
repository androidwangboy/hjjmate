package vip.mate.workflow.dify.service;

// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：实现人工审批收件箱（分页/日期/倒序）、详情读取与幂等决策，并从引擎断点续跑；代码来源：AI生成

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
// 修改人:祝奔；时间：2026-12-25T10:22:02.684Z；修改原因/内容：会话回退取消 Dify 待审批需事务注解；代码来源：AI生成
import org.springframework.transaction.annotation.Transactional;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
// 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：R5 可靠投递需要并发去重集合与后台扫描；代码来源：AI生成
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
// 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：R5 扫描器需把耗时续跑移出共享单线程调度器；代码来源：AI生成
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Dify 人工审批：待办列表、详情与幂等结算；结算成功后从持久化的引擎断点续跑原运行。 */
@Slf4j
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

    // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：R5 续跑中 runId 去重，避免重复 decide/SSE 重入触发同一暂停的并发续跑；代码来源：AI生成
    private final Set<Long> resumingRunIds = ConcurrentHashMap.newKeySet();
    // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：扫描器的续跑可能很慢，投递到虚拟线程，避免阻塞全局单线程调度器；代码来源：AI生成
    private final ExecutorService recoveryExecutor = Executors.newVirtualThreadPerTaskExecutor();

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

    /** 待当前用户审批的分页列表；status 为空表示仅 PENDING，否则按指定状态过滤。默认倒序。workflowId 非空时按流程过滤。 */
    // 修改人:祝奔；时间：2026-12-25T10:30:39.041Z；修改原因/内容：待审批列表增加按流程 id（workflowId）过滤；代码来源：AI生成
    public IPage<DifyApprovalSummary> listInbox(long workspaceId, Long workflowId, String username, String status,
                                                 LocalDate startDate, LocalDate endDate, int page, int size) {
        String effectiveStatus = status == null || status.isBlank() ? DifyRunStates.PAUSE_PENDING : status;
        LambdaQueryWrapper<DifyPauseStateEntity> query = new LambdaQueryWrapper<DifyPauseStateEntity>()
                .eq(DifyPauseStateEntity::getWorkspaceId, workspaceId)
                // 修改人:祝奔；时间：2026-12-25T10:30:39.041Z；修改原因/内容：按流程 id 过滤未审批暂停行；代码来源：AI生成
                .eq(workflowId != null, DifyPauseStateEntity::getWorkflowId, workflowId)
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

    // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：R5 可靠投递改造——CAS 将 PENDING 推进到 RESUMING（中间态）并记录决策，
    //   保留 run.pauseRef 直到续跑真正落终态；重复请求可重入，崩溃后由扫描器驱动续跑，不再出现"已结算却无从续跑"的悬挂；代码来源：AI生成
    /** 快速结算审批：校验 + CAS 落库到 RESUMING 中间态，不触碰 pauseRef，不执行耗时的图续跑。 */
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
        // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：收紧审批人校验——匿名用户名不得审批；pauseToken 仍按前端现状可选，但一旦提供必须匹配；代码来源：AI生成
        if (username == null || username.isBlank()) {
            throw new IllegalStateException("当前用户无权审批该待办");
        }
        DifyPauseStateEntity pause = requirePause(workspaceId, pauseId);
        if (request.pauseToken() != null && !request.pauseToken().isBlank()
                && !request.pauseToken().equals(pause.getPauseToken())) {
            throw new IllegalArgumentException("审批凭证不匹配");
        }
        if (!isApprover(pause, username)) {
            throw new IllegalStateException("当前用户无权审批该待办");
        }
        DifyWorkflowRunEntity run = runMapper.selectById(pause.getRunId());
        if (run == null) {
            throw new IllegalStateException("审批对应的运行不存在");
        }

        // 可重入：运行已不在等待态说明已结算完成，直接返回结算态上下文（resume 会从库里二次确认后 no-op）。
        if (!DifyRunStates.WAITING_APPROVAL.equals(run.getState())) {
            return new DifyDecisionContext(workspaceId, run.getId(),
                    run.getWorkflowId() == null ? 0L : run.getWorkflowId(), pauseId,
                    username, request.comment(), decision, run, pause, true);
        }

        int affected = pauseMapper.update(new LambdaUpdateWrapper<DifyPauseStateEntity>()
                .eq(DifyPauseStateEntity::getId, pause.getId())
                .eq(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_PENDING)
                .set(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_RESUMING)
                .set(DifyPauseStateEntity::getDecision, decision)
                .set(DifyPauseStateEntity::getDecidedBy, username)
                .set(DifyPauseStateEntity::getComment, request.comment())
                .set(DifyPauseStateEntity::getResumedAt, LocalDateTime.now()));
        if (affected == 0) {
            // 已被另一请求结算或正在续跑：重入读取当前状态，运行仍在等待则允许 resume 再驱动一次（resume 内有去重与终态校验）。
            DifyPauseStateEntity current = pauseMapper.selectById(pauseId);
            DifyWorkflowRunEntity currentRun = runMapper.selectById(pause.getRunId());
            boolean needResume = currentRun != null
                    && DifyRunStates.WAITING_APPROVAL.equals(currentRun.getState());
            String effectiveDecision = current == null || current.getDecision() == null
                    ? decision : current.getDecision();
            return new DifyDecisionContext(workspaceId, pause.getRunId(),
                    currentRun == null || currentRun.getWorkflowId() == null ? 0L : currentRun.getWorkflowId(),
                    pauseId, username, request.comment(), effectiveDecision, currentRun, current, !needResume);
        }

        return new DifyDecisionContext(workspaceId, run.getId(),
                run.getWorkflowId() == null ? 0L : run.getWorkflowId(), pauseId,
                username, request.comment(), decision, run, pause, false);
    }

    // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：R5 续跑可重入——以数据库当前运行状态为准做幂等判定，并在本 JVM 内按 runId 去重，
    //   避免重复 decide/SSE 重入并发执行同一断点；续跑终态与 pauseRef 清理在同一事务内完成；代码来源：AI生成
    /** 从审批断点续跑剩余图并落终态；sink 用于把节点执行进度广播给审批端。 */
    public DifyRunExecutionResponse resume(DifyDecisionContext ctx, DifyNodeEventSink sink) {
        if (ctx.run() == null) {
            return workflowService.getRun(ctx.workspaceId(), ctx.runId());
        }
        // 幂等：以库为准，运行已非等待审批态说明已结算/续跑完成，直接返回当前结果。
        DifyWorkflowRunEntity live = runMapper.selectById(ctx.runId());
        if (live == null || !DifyRunStates.WAITING_APPROVAL.equals(live.getState())) {
            return workflowService.getRun(ctx.workspaceId(), ctx.runId());
        }
        // 本 JVM 内去重：同一运行的续跑只允许一个线程进入，重复请求读取当前状态即可。
        if (!resumingRunIds.add(ctx.runId())) {
            return workflowService.getRun(ctx.workspaceId(), ctx.runId());
        }
        try {
            // 拿锁后二次确认，避免等待期间已被其他路径结算。
            live = runMapper.selectById(ctx.runId());
            if (live == null || !DifyRunStates.WAITING_APPROVAL.equals(live.getState())) {
                return workflowService.getRun(ctx.workspaceId(), ctx.runId());
            }
            // 修改人:祝奔；时间：2026-12-15T06:12:40.538Z；修改原因/内容：驳回也走引擎断点续跑，让 HumanNode 按 reject handle 执行后续分支并记录节点轨迹；代码来源：AI生成
            resumeFromPause(ctx.workspaceId(), live, ctx.pause(), ctx.username(),
                    ctx.comment(), ctx.decision(), sink);
        } catch (RuntimeException e) {
            // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：R5 续跑失败同样落终态并清 pauseRef，暂停行落 FAILED，
            //   确保运行不悬挂且扫描器不会无限重试同一个已失败暂停；代码来源：AI生成
            transactionTemplate().executeWithoutResult(status -> {
                DifyWorkflowRunEntity failed = runMapper.selectById(ctx.runId());
                if (failed != null && DifyRunStates.WAITING_APPROVAL.equals(failed.getState())) {
                    failed.setState(DifyRunStates.FAILED);
                    failed.setErrorMessage(e.getMessage());
                    failed.setPauseRef(null);
                    failed.setCompletedAt(LocalDateTime.now());
                    runMapper.updateById(failed);
                }
                pauseMapper.update(new LambdaUpdateWrapper<DifyPauseStateEntity>()
                        .eq(DifyPauseStateEntity::getId, ctx.pauseId())
                        .eq(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_RESUMING)
                        .set(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_FAILED)
                        .set(DifyPauseStateEntity::getResumedAt, LocalDateTime.now()));
            });
            throw e;
        } finally {
            resumingRunIds.remove(ctx.runId());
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

    // 修改人:祝奔；时间：2026-12-25T08:00:41.297Z；修改原因/内容：按会话查 Dify 收件箱待审批，供 /chat/{conversationId}/pending-approvals hydration 合并，避免前端反向对齐把 dify: 审批误判 expired；代码来源：AI生成
    /**
     * 查询指定会话下、当前用户有权审批的 Dify PENDING 待办，字段与原生 tool approval
     * 对齐（{@code pendingId = "dify:" + pauseId}），供前端 hydration 使用。
     */
    public List<Map<String, Object>> listPendingByConversation(long workspaceId, String username,
                                                               String conversationId) {
        if (conversationId == null || conversationId.isBlank() || username == null || username.isBlank()) {
            return List.of();
        }
        List<DifyPauseStateEntity> pauses = pauseMapper.selectList(
                new LambdaQueryWrapper<DifyPauseStateEntity>()
                        .eq(DifyPauseStateEntity::getWorkspaceId, workspaceId)
                        .eq(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_PENDING)
                        .orderByDesc(DifyPauseStateEntity::getPausedAt));
        List<Map<String, Object>> out = new ArrayList<>();
        for (DifyPauseStateEntity pause : pauses) {
            if (!DifyRunStates.PAUSE_PENDING.equals(pause.getStatus())) continue;
            if (!isApprover(pause, username)) continue;
            DifyWorkflowRunEntity run = runMapper.selectById(pause.getRunId());
            if (run == null || !conversationId.equals(run.getConversationId())) continue;
            DifyWorkflowEntity workflow = run.getWorkflowId() == null
                    ? null : workflowMapper.selectById(run.getWorkflowId());
            String toolName = workflow != null && workflow.getName() != null && !workflow.getName().isBlank()
                    ? workflow.getName()
                    : "Dify 工作流";
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("pendingId", "dify:" + pause.getId());
            entry.put("conversationId", conversationId);
            entry.put("toolName", toolName);
            entry.put("toolArguments", "");
            entry.put("reason", "工作流「" + toolName + "」等待人工审批");
            entry.put("status", "pending");
            entry.put("createdAt", pause.getPausedAt() != null ? pause.getPausedAt().toString() : null);
            out.add(entry);
        }
        return out;
    }

    // 修改人:祝奔；时间：2026-12-25T10:22:02.684Z；修改原因/内容：会话回退/撤回时按 conversation_id 取消未审批的 Dify 暂停行并中止对应运行，避免残留可审批的僵尸待办；代码来源：AI生成
    /**
     * 按会话取消所有处于 PENDING 的 Dify 人工审批暂停行，并把对应运行置为 ABORTED、清空 pauseRef。
     * 供会话回退/消息撤回调用，避免已被回退的消息仍残留可审批的待办卡片。
     *
     * @return 实际取消的暂停行数量
     */
    @Transactional
    public int cancelPendingByConversation(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return 0;
        }
        List<DifyWorkflowRunEntity> runs = runMapper.selectList(new LambdaQueryWrapper<DifyWorkflowRunEntity>()
                .eq(DifyWorkflowRunEntity::getConversationId, conversationId));
        if (runs.isEmpty()) {
            return 0;
        }
        List<Long> runIds = runs.stream().map(DifyWorkflowRunEntity::getId).toList();
        List<DifyPauseStateEntity> pauses = pauseMapper.selectList(new LambdaQueryWrapper<DifyPauseStateEntity>()
                .in(DifyPauseStateEntity::getRunId, runIds)
                .eq(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_PENDING));
        if (pauses.isEmpty()) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now();
        int cancelled = 0;
        for (DifyPauseStateEntity pause : pauses) {
            int affected = pauseMapper.update(new LambdaUpdateWrapper<DifyPauseStateEntity>()
                    .eq(DifyPauseStateEntity::getId, pause.getId())
                    .eq(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_PENDING)
                    .set(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_CANCELLED)
                    .set(DifyPauseStateEntity::getResumedAt, now));
            if (affected == 0) {
                continue;
            }
            // 同步中止对应运行并清 pauseRef，避免 WAITING_APPROVAL 僵尸运行被扫描器再次处理。
            runMapper.update(new LambdaUpdateWrapper<DifyWorkflowRunEntity>()
                    .eq(DifyWorkflowRunEntity::getId, pause.getRunId())
                    .eq(DifyWorkflowRunEntity::getState, DifyRunStates.WAITING_APPROVAL)
                    .set(DifyWorkflowRunEntity::getState, DifyRunStates.ABORTED)
                    .set(DifyWorkflowRunEntity::getCompletedAt, now)
                    .set(DifyWorkflowRunEntity::getPauseRef, null));
            cancelled++;
        }
        if (cancelled > 0) {
            log.info("[Dify] 会话回退取消待审批: conversationId={}, cancelled={}", conversationId, cancelled);
        }
        return cancelled;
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
        // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：R5 可靠投递的提交点——运行终态、清空 pauseRef、暂停行落终态在同一事务内完成，
        //   只有续跑真正成功后才销毁断点引用；崩溃在提交前则 pause 仍为 RESUMING，可被扫描器重入；代码来源：AI生成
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
            // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：断点引用仅在续跑落终态时清空，与运行终态同一事务；代码来源：AI生成
            run.setPauseRef(null);
            runMapper.updateById(run);
            // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：暂停行从 RESUMING 推进到最终审批态，供收件箱/审计展示；代码来源：AI生成
            pauseMapper.update(new LambdaUpdateWrapper<DifyPauseStateEntity>()
                    .eq(DifyPauseStateEntity::getId, pause.getId())
                    .eq(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_RESUMING)
                    .set(DifyPauseStateEntity::getStatus, decision)
                    .set(DifyPauseStateEntity::getResumedAt, LocalDateTime.now()));
        });
    }

    // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：R5 可靠投递扫描器——崩溃恢复与审批超时统一由后台任务驱动，
    //   RESUMING 卡住的审批自动重续跑，PENDING 超过 resumeDeadline 的自动驳回；代码来源：AI生成
    /** 后台扫描：恢复中断的续跑（RESUMING），并对超时未审批自动驳回，避免运行永久悬挂。 */
    @Scheduled(fixedDelayString = "${mateclaw.dify.approval-scan-ms:30000}", initialDelay = 30000)
    public void scanStalledApprovals() {
        // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：扫描仅做轻量查询，耗时续跑投递到虚拟线程，不阻塞共享调度器；代码来源：AI生成
        recoveryExecutor.execute(() -> {
            LocalDateTime now = LocalDateTime.now();
            try {
                recoverResuming(now);
                expirePending(now);
            } catch (RuntimeException e) {
                log.error("Dify 审批扫描异常: {}", e.getMessage(), e);
            }
        });
    }

    /** 决策已落库但仍停留在 RESUMING 的暂停（进程崩溃发生在续跑提交前）：重入续跑。 */
    private void recoverResuming(LocalDateTime now) {
        List<DifyPauseStateEntity> stalled = pauseMapper.selectList(new LambdaQueryWrapper<DifyPauseStateEntity>()
                .eq(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_RESUMING)
                .le(DifyPauseStateEntity::getResumedAt, now.minusMinutes(1)));
        for (DifyPauseStateEntity pause : stalled) {
            DifyWorkflowRunEntity run = runMapper.selectById(pause.getRunId());
            if (run == null || !DifyRunStates.WAITING_APPROVAL.equals(run.getState())) {
                continue;
            }
            // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：扫描器使用系统身份重入，决策沿用暂停行已落库的值；代码来源：AI生成
            String decision = pause.getDecision() == null ? DifyRunStates.PAUSE_APPROVED : pause.getDecision();
            DifyDecisionContext ctx = new DifyDecisionContext(run.getWorkspaceId() == null ? 0L : run.getWorkspaceId(),
                    run.getId(), run.getWorkflowId() == null ? 0L : run.getWorkflowId(), pause.getId(),
                    pause.getDecidedBy() == null ? "system" : pause.getDecidedBy(), pause.getComment(),
                    decision, run, pause, false);
            try {
                resume(ctx, DifyNodeEventSink.NOOP);
                log.info("Dify 审批续跑恢复成功: pauseId={}, runId={}", pause.getId(), run.getId());
            } catch (RuntimeException e) {
                // resume 内部已落失败终态，扫描器不重复处理，记录日志供排查。
                log.warn("Dify 审批续跑恢复失败: pauseId={}, runId={}, error={}",
                        pause.getId(), run.getId(), e.getMessage());
            }
        }
    }

    /** 超时未审批：resumeDeadline 已过仍为 PENDING 的暂停，CAS 推进到 RESUMING 后自动驳回并续跑。 */
    private void expirePending(LocalDateTime now) {
        List<DifyPauseStateEntity> expired = pauseMapper.selectList(new LambdaQueryWrapper<DifyPauseStateEntity>()
                .eq(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_PENDING)
                .isNotNull(DifyPauseStateEntity::getResumeDeadline)
                .le(DifyPauseStateEntity::getResumeDeadline, now));
        for (DifyPauseStateEntity pause : expired) {
            int affected = pauseMapper.update(new LambdaUpdateWrapper<DifyPauseStateEntity>()
                    .eq(DifyPauseStateEntity::getId, pause.getId())
                    .eq(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_PENDING)
                    .set(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_RESUMING)
                    .set(DifyPauseStateEntity::getDecision, DifyRunStates.PAUSE_REJECTED)
                    .set(DifyPauseStateEntity::getDecidedBy, "system-timeout")
                    .set(DifyPauseStateEntity::getComment, "审批超时自动驳回")
                    .set(DifyPauseStateEntity::getResumedAt, now));
            if (affected == 0) {
                continue;
            }
            DifyWorkflowRunEntity run = runMapper.selectById(pause.getRunId());
            if (run == null || !DifyRunStates.WAITING_APPROVAL.equals(run.getState())) {
                continue;
            }
            // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：超时自动驳回后复用同一套可靠续跑链路，让 reject 分支照常执行并落终态；代码来源：AI生成
            pause.setDecision(DifyRunStates.PAUSE_REJECTED);
            pause.setStatus(DifyRunStates.PAUSE_RESUMING);
            DifyDecisionContext ctx = new DifyDecisionContext(run.getWorkspaceId() == null ? 0L : run.getWorkspaceId(),
                    run.getId(), run.getWorkflowId() == null ? 0L : run.getWorkflowId(), pause.getId(),
                    "system-timeout", "审批超时自动驳回", DifyRunStates.PAUSE_REJECTED, run, pause, false);
            try {
                resume(ctx, DifyNodeEventSink.NOOP);
                log.info("Dify 审批超时自动驳回: pauseId={}, runId={}", pause.getId(), run.getId());
            } catch (RuntimeException e) {
                log.warn("Dify 审批超时续跑失败: pauseId={}, runId={}, error={}",
                        pause.getId(), run.getId(), e.getMessage());
            }
        }
    }
}
