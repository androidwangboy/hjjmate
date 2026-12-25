package vip.mate.workflow.dify.api;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 兼容工作流独立 API 骨架；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:08:06.344Z；修改原因/内容：第3步接通编译诊断与 DSL 导出端点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T04:30:58.636Z；修改原因/内容：第11步接通运行、中止、失败点重跑与运行查询端点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T05:50:29.348Z；修改原因/内容：第12步增加灰度配置开关；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T06:10:54.243Z；修改原因/内容：接通创建、复制、删除、覆盖导入与元数据更新端点；代码来源：AI生成

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
// 修改人:祝奔；时间：2026-12-14T09:12:48.000Z；修改原因/内容：修正 IPage 导入路径为 core.metadata；代码来源：AI生成
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
// 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：新增调试文件上传端点，引入日志注解与 multipart 相关类；代码来源：AI生成
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import vip.mate.common.result.R;
// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：引入人工审批 DTO 与服务；代码来源：AI生成
import vip.mate.workflow.dify.api.dto.DifyApprovalDetail;
import vip.mate.workflow.dify.api.dto.DifyApprovalRequest;
import vip.mate.workflow.dify.api.dto.DifyApprovalSummary;
import vip.mate.workflow.dify.service.DifyApprovalService;
// 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：审批决策 SSE 流需要结算上下文与节点事件 sink；代码来源：AI生成
import vip.mate.workflow.dify.service.DifyApprovalService.DifyDecisionContext;
import vip.mate.workflow.dify.stream.DifyNodeEventSink;
import vip.mate.workflow.dify.api.dto.DifyModelMappingRequest;
import vip.mate.workflow.dify.api.dto.DifyPublishRequest;
import vip.mate.workflow.dify.api.dto.DifyPublishResult;
import vip.mate.workflow.dify.api.dto.DifyPublishedWorkflow;
import vip.mate.workflow.dify.api.dto.DifyFileUploadResponse;
import vip.mate.workflow.dify.api.dto.DifyWorkflowCreateRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowMetaRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowDraftRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowImportRequest;
import vip.mate.workflow.dify.api.dto.DifyRunExecutionResponse;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunSummary;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRevisionSummary;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunRequest;
import vip.mate.workflow.dify.dto.DifyImportResult;
import vip.mate.workflow.dify.model.DifyModelMappingEntity;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.service.DifyWorkflowService;
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：引入 SSE 注册表与事件名，新增工作流流式运行端点；代码来源：AI生成
import vip.mate.workflow.dify.stream.DifyRunStreamRegistry;
import vip.mate.workflow.dify.stream.DifyStreamEventNames;
import vip.mate.workspace.core.annotation.RequireWorkspaceRole;
// 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：复用工作区上传目录解析，保证文件落在工作区可访问范围内；代码来源：AI生成
import vip.mate.workspace.core.service.ChatUploadLocationResolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.List;
import java.util.Map;

/** Dify 兼容工作流 REST 入口，与现有 /api/v1/workflows 完全隔离。 */
@Tag(name = "Dify 兼容工作流")
@RestController
@Slf4j
@ConditionalOnProperty(name = "mateclaw.dify-workflow.enabled", havingValue = "true", matchIfMissing = true)
@RequestMapping("/api/v1/dify/workflows")
@RequiredArgsConstructor
public class DifyWorkflowController {

    private static final R<?> NOT_IMPLEMENTED = R.fail(501, "该端点将在后续步骤实现");

    private final DifyWorkflowService workflowService;
    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：注入流式运行注册表，并参照 ChatController 使用虚拟线程执行图；代码来源：AI生成
    private final DifyRunStreamRegistry streamRegistry;
    // 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：复用工作区上传目录解析，保证调试上传文件落在工作区可访问范围内；代码来源：AI生成
    private final ChatUploadLocationResolver uploadLocationResolver;
    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：注入人工审批服务；代码来源：AI生成
    private final DifyApprovalService approvalService;
    private final ExecutorService sseExecutor = Executors.newVirtualThreadPerTaskExecutor();

    @Operation(summary = "List Dify workflows in the workspace")
    @GetMapping
    public R<List<DifyWorkflowEntity>> list(@RequestHeader("X-Workspace-Id") long workspaceId) {
        return R.ok(workflowService.listByWorkspace(workspaceId));
    }

    @Operation(summary = "Get a Dify workflow by id")
    @GetMapping("/{id}")
    public R<DifyWorkflowEntity> get(@RequestHeader("X-Workspace-Id") long workspaceId,
                                     @PathVariable long id) {
        return R.ok(workflowService.getById(workspaceId, id));
    }

    @Operation(summary = "Create a blank Dify workflow")
    @PostMapping
    public R<DifyWorkflowEntity> create(@RequestHeader("X-Workspace-Id") long workspaceId,
                                        @RequestBody DifyWorkflowCreateRequest request) {
        return R.ok(workflowService.create(workspaceId, request));
    }

    @Operation(summary = "Update Dify workflow name and description")
    @PutMapping("/{id}/meta")
    public R<DifyWorkflowEntity> updateMeta(@RequestHeader("X-Workspace-Id") long workspaceId,
                                            @PathVariable long id,
                                            @RequestBody DifyWorkflowMetaRequest request) {
        return R.ok(workflowService.updateMetadata(workspaceId, id, request));
    }

    @Operation(summary = "Duplicate a Dify workflow")
    @PostMapping("/{id}/copy")
    public R<DifyWorkflowEntity> copy(@RequestHeader("X-Workspace-Id") long workspaceId,
                                      @PathVariable long id,
                                      @RequestBody(required = false) DifyWorkflowMetaRequest request) {
        return R.ok(workflowService.copy(workspaceId, id, request));
    }

    @Operation(summary = "Delete a Dify workflow")
    @DeleteMapping("/{id}")
    public R<?> delete(@RequestHeader("X-Workspace-Id") long workspaceId,
                       @PathVariable long id) {
        workflowService.delete(workspaceId, id);
        return R.ok();
    }

    @Operation(summary = "Import raw Dify DSL into an existing workflow")
    @PostMapping("/{id}/import")
    public R<DifyWorkflowEntity> importInto(@RequestHeader("X-Workspace-Id") long workspaceId,
                                            @PathVariable long id,
                                            @RequestBody DifyWorkflowImportRequest request) {
        return R.ok(workflowService.importInto(workspaceId, id, request.getYaml()));
    }

    @Operation(summary = "Import raw Dify DSL (0.3.1-0.6.0)")
    @PostMapping("/import")
    public R<DifyWorkflowEntity> importWorkflow(@RequestHeader("X-Workspace-Id") long workspaceId,
                                                @RequestBody DifyWorkflowImportRequest request) {
        return R.ok(workflowService.importDraft(workspaceId, request));
    }

    @Operation(summary = "Save Dify workflow draft")
    @PutMapping("/{id}/draft")
    public R<DifyWorkflowEntity> saveDraft(@RequestHeader("X-Workspace-Id") long workspaceId,
                                           @PathVariable long id,
                                           @RequestBody DifyWorkflowDraftRequest request) {
        return R.ok(workflowService.saveDraft(workspaceId, id, request));
    }

    @Operation(summary = "Compile a Dify workflow and return diagnostics")
    @PostMapping("/{id}/compile")
    public R<DifyImportResult> compile(@RequestHeader("X-Workspace-Id") long workspaceId,
                                       @PathVariable long id) {
        return R.ok(workflowService.compileDraft(workspaceId, id));
    }

    // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：接通发布、已发布快照查询与调试运行端点；正式运行只执行发布快照；代码来源：AI生成
    @Operation(summary = "Publish a Dify workflow")
    @PostMapping("/{id}/publish")
    public R<DifyPublishResult> publish(@RequestHeader("X-Workspace-Id") long workspaceId,
                                        @PathVariable long id,
                                        @RequestBody(required = false) DifyPublishRequest request) {
        return R.ok(workflowService.publish(workspaceId, id, request == null ? null : request.getNote()));
    }

    @Operation(summary = "Get the currently published Dify workflow snapshot")
    @GetMapping("/{id}/published")
    public R<DifyPublishedWorkflow> published(@RequestHeader("X-Workspace-Id") long workspaceId,
                                              @PathVariable long id) {
        return R.ok(workflowService.getPublished(workspaceId, id));
    }

    // 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：增加版本历史分页、版本详情图与按版本导出 DSL 端点；代码来源：AI生成
    @Operation(summary = "List published revisions (paginated, newest first)")
    @GetMapping("/{id}/revisions")
    public R<Map<String, Object>> listRevisions(@RequestHeader("X-Workspace-Id") long workspaceId,
                                                @PathVariable long id,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        IPage<DifyWorkflowRevisionSummary> result = workflowService.listRevisions(workspaceId, id, page, size);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", result.getRecords());
        data.put("total", result.getTotal());
        data.put("page", result.getCurrent());
        data.put("size", result.getSize());
        return R.ok(data);
    }

    @Operation(summary = "Get a published revision graph")
    @GetMapping("/revisions/{revisionId}")
    public R<Map<String, Object>> getRevision(@RequestHeader("X-Workspace-Id") long workspaceId,
                                              @PathVariable long revisionId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("graphJson", workflowService.getRevisionGraph(workspaceId, revisionId));
        return R.ok(data);
    }

    @Operation(summary = "Export a published revision as Dify DSL 0.6.0")
    @PostMapping("/revisions/{revisionId}/export")
    public R<String> exportRevision(@RequestHeader("X-Workspace-Id") long workspaceId,
                                    @PathVariable long revisionId) {
        return R.ok(workflowService.exportRevision(workspaceId, revisionId));
    }

    // 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：增加工作流运行记录查询端点；代码来源：AI生成
    // 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：运行记录查询端点增加 startDate/endDate 日期参数；代码来源：AI生成
    // 修改人:祝奔；时间：2026-12-14T09:08:39.000Z；修改原因/内容：运行记录改为分页端点，默认 15 条/页、最多 100 条/页；代码来源：AI生成
    @Operation(summary = "List Dify workflow runs (paginated)")
    @GetMapping("/{id}/runs")
    public R<Map<String, Object>> listRuns(@RequestHeader("X-Workspace-Id") long workspaceId,
                                           @PathVariable long id,
                                           @RequestParam(required = false) String runType,
                                           @RequestParam(required = false)
                                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                           @RequestParam(required = false)
                                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "15") int size) {
        IPage<DifyWorkflowRunSummary> result = workflowService.listRuns(
                workspaceId, id, runType, startDate, endDate, page, size);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", result.getRecords());
        data.put("total", result.getTotal());
        data.put("page", result.getCurrent());
        data.put("size", result.getSize());
        return R.ok(data);
    }

    @Operation(summary = "Run a Dify workflow (published revision only)")
    @PostMapping("/{id}/runs")
    public R<DifyRunExecutionResponse> run(@RequestHeader("X-Workspace-Id") long workspaceId,
                                           @PathVariable long id,
                                           @RequestBody(required = false) DifyWorkflowRunRequest request) {
        return R.ok(workflowService.startRun(workspaceId, id,
                request == null ? new DifyWorkflowRunRequest() : request));
    }

    @Operation(summary = "Debug a Dify workflow against the current draft")
    @PostMapping("/{id}/debug-runs")
    public R<DifyRunExecutionResponse> debugRun(@RequestHeader("X-Workspace-Id") long workspaceId,
                                                @PathVariable long id,
                                                @RequestBody(required = false) DifyWorkflowRunRequest request) {
        return R.ok(workflowService.startDebugRun(workspaceId, id,
                request == null ? new DifyWorkflowRunRequest() : request));
    }

    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：新增流式调试端点，短事务建运行行后立即返回 SSE，图执行派发到虚拟线程并广播节点/正文事件；代码来源：AI生成
    @Operation(summary = "Debug a Dify workflow draft with SSE streaming")
    @PostMapping(value = "/{id}/debug-runs/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter debugRunStream(@RequestHeader("X-Workspace-Id") long workspaceId,
                                     @PathVariable long id,
                                     @RequestBody(required = false) DifyWorkflowRunRequest request,
                                     Authentication auth) {
        return streamRun(workspaceId, id, request, auth, true);
    }

    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：对称新增正式发布版本的流式运行端点；代码来源：AI生成
    @Operation(summary = "Run a published Dify workflow with SSE streaming")
    @PostMapping(value = "/{id}/runs/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter runStream(@RequestHeader("X-Workspace-Id") long workspaceId,
                                @PathVariable long id,
                                @RequestBody(required = false) DifyWorkflowRunRequest request,
                                Authentication auth) {
        return streamRun(workspaceId, id, request, auth, false);
    }

    private SseEmitter streamRun(long workspaceId, long id, DifyWorkflowRunRequest request,
                                 Authentication auth, boolean debug) {
        DifyWorkflowRunRequest payload = request == null ? new DifyWorkflowRunRequest() : request;
        String username = auth == null ? null : auth.getName();
        // 请求线程上解析 baseUrl，异步线程中 ServletUriComponentsBuilder 已无请求上下文
        String baseUrl = resolveRequestBaseUrl();

        DifyRunExecutionResponse prepared = debug
                ? workflowService.prepareDebugRun(workspaceId, id, payload)
                : workflowService.prepareRun(workspaceId, id, payload);
        long runId = prepared.runId();
        String mode = debug ? "debug" : "published";
        SseEmitter emitter = streamRegistry.register(runId, id, mode);
        Map<String, Object> started = new LinkedHashMap<>();
        started.put("runId", runId);
        started.put("workflowId", id);
        started.put("mode", mode);
        streamRegistry.broadcast(runId, DifyStreamEventNames.STREAM_STARTED, started);

        sseExecutor.execute(() -> {
            try {
                DifyRunExecutionResponse result = workflowService.executeStreamRun(
                        workspaceId, runId, streamRegistry.sink(runId), username, baseUrl);
                Map<String, Object> complete = new LinkedHashMap<>();
                complete.put("runId", runId);
                complete.put("status", result.state());
                streamRegistry.broadcast(runId, DifyStreamEventNames.MESSAGE_COMPLETE, complete);

                Map<String, Object> done = new LinkedHashMap<>();
                done.put("runId", runId);
                done.put("state", result.state());
                done.put("outputJson", result.outputJson());
                done.put("nodeExecutions", result.nodeExecutions());
                done.put("elapsedMs", result.elapsedMs());
                done.put("failedNodeId", result.failedNodeId());
                done.put("errorMessage", result.errorMessage());
                streamRegistry.broadcast(runId, DifyStreamEventNames.DONE, done);
            } catch (Exception e) {
                Map<String, Object> error = new LinkedHashMap<>();
                error.put("runId", runId);
                error.put("message", e.getMessage());
                streamRegistry.broadcast(runId, DifyStreamEventNames.ERROR, error);
            } finally {
                streamRegistry.complete(runId);
            }
        });
        return emitter;
    }

    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：新增停止信号端点，图引擎在波次边界协作式中止流式运行；代码来源：AI生成
    @Operation(summary = "Request stop for a Dify workflow run")
    @PostMapping("/runs/{runId}/stop")
    public R<Map<String, Object>> stopRun(@RequestHeader("X-Workspace-Id") long workspaceId,
                                          @PathVariable long runId) {
        workflowService.getRun(workspaceId, runId);
        streamRegistry.requestStop(runId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("runId", runId);
        data.put("stopRequested", true);
        return R.ok(data);
    }

    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批收件箱：分页列表、详情与幂等决策端点；代码来源：AI生成
    @Operation(summary = "List Dify approvals pending for current user (paginated)")
    @GetMapping("/approvals")
    @RequireWorkspaceRole("viewer")
    public R<Map<String, Object>> listApprovals(@RequestHeader("X-Workspace-Id") long workspaceId,
                                                Authentication auth,
                                                // 修改人:祝奔；时间：2026-12-25T10:30:39.041Z；修改原因/内容：待审批列表支持按流程 id（workflowId）过滤查询；代码来源：AI生成
                                                @RequestParam(required = false) Long workflowId,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false)
                                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                                @RequestParam(required = false)
                                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "15") int size) {
        String username = auth == null ? null : auth.getName();
        IPage<DifyApprovalSummary> result = approvalService.listInbox(
                // 修改人:祝奔；时间：2026-12-25T10:30:39.041Z；修改原因/内容：将 workflowId 透传至待审批查询；代码来源：AI生成
                workspaceId, workflowId, username, status, startDate, endDate, page, size);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", result.getRecords());
        data.put("total", result.getTotal());
        data.put("page", result.getCurrent());
        data.put("size", result.getSize());
        return R.ok(data);
    }

    @Operation(summary = "Get Dify approval detail with reviewable material")
    @GetMapping("/approvals/{pauseId}")
    @RequireWorkspaceRole("viewer")
    public R<DifyApprovalDetail> getApproval(@RequestHeader("X-Workspace-Id") long workspaceId,
                                             Authentication auth,
                                             @PathVariable long pauseId) {
        String username = auth == null ? null : auth.getName();
        return R.ok(approvalService.getDetail(workspaceId, username, pauseId));
    }

    @Operation(summary = "Approve or reject a Dify approval")
    @PostMapping("/approvals/{pauseId}/decide")
    @RequireWorkspaceRole("viewer")
    public R<DifyRunExecutionResponse> decideApproval(@RequestHeader("X-Workspace-Id") long workspaceId,
                                                      Authentication auth,
                                                      @PathVariable long pauseId,
                                                      @RequestBody DifyApprovalRequest request) {
        String username = auth == null ? null : auth.getName();
        // 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：原同步端点改为“快速结算 + 同步续跑”组合，保持既有调用方语义不变；代码来源：AI生成
        DifyDecisionContext decision = approvalService.decide(workspaceId, username, pauseId, request);
        return R.ok(approvalService.resume(decision, DifyNodeEventSink.NOOP));
    }

    // 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：新增审批决策 SSE 端点，结算即时返回，续跑派发虚拟线程并通过 runId 流推送节点进度与终态，解决专家节点慢导致按钮长时间变灰；代码来源：AI生成
    @Operation(summary = "Approve or reject a Dify approval with SSE streaming of resumed run")
    @PostMapping(value = "/approvals/{pauseId}/decide/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @RequireWorkspaceRole("viewer")
    public SseEmitter decideApprovalStream(@RequestHeader("X-Workspace-Id") long workspaceId,
                                           Authentication auth,
                                           @PathVariable long pauseId,
                                           @RequestBody DifyApprovalRequest request) {
        String username = auth == null ? null : auth.getName();
        // 请求线程只做快速结算，毫秒级返回 emitter，不等待下游专家/LLM 节点。
        DifyDecisionContext decision = approvalService.decide(workspaceId, username, pauseId, request);
        long runId = decision.runId();
        SseEmitter emitter = streamRegistry.register(runId, decision.workflowId(), "approval");
        Map<String, Object> started = new LinkedHashMap<>();
        started.put("runId", runId);
        started.put("pauseId", pauseId);
        started.put("workflowId", decision.workflowId());
        started.put("decision", decision.decision());
        started.put("alreadySettled", decision.settled());
        streamRegistry.broadcast(runId, DifyStreamEventNames.STREAM_STARTED, started);

        sseExecutor.execute(() -> {
            try {
                DifyRunExecutionResponse result = approvalService.resume(decision, streamRegistry.sink(runId));
                Map<String, Object> done = new LinkedHashMap<>();
                done.put("runId", runId);
                done.put("state", result.state());
                done.put("outputJson", result.outputJson());
                done.put("nodeExecutions", result.nodeExecutions());
                done.put("elapsedMs", result.elapsedMs());
                done.put("failedNodeId", result.failedNodeId());
                done.put("errorMessage", result.errorMessage());
                streamRegistry.broadcast(runId, DifyStreamEventNames.DONE, done);
            } catch (Exception e) {
                Map<String, Object> error = new LinkedHashMap<>();
                error.put("runId", runId);
                error.put("message", e.getMessage());
                streamRegistry.broadcast(runId, DifyStreamEventNames.ERROR, error);
            } finally {
                streamRegistry.complete(runId);
            }
        });
        return emitter;
    }

    @Operation(summary = "Get a Dify workflow run")
    @GetMapping("/runs/{runId}")
    public R<DifyRunExecutionResponse> getRun(@RequestHeader("X-Workspace-Id") long workspaceId,
                                              @PathVariable long runId) {
        return R.ok(workflowService.getRun(workspaceId, runId));
    }

    @Operation(summary = "Abort a Dify workflow run")
    @PostMapping("/runs/{runId}/abort")
    public R<DifyRunExecutionResponse> abortRun(@RequestHeader("X-Workspace-Id") long workspaceId,
                                                @PathVariable long runId) {
        return R.ok(workflowService.abortRun(workspaceId, runId));
    }

    @Operation(summary = "Retry a Dify workflow run from its failed node")
    @PostMapping("/runs/{runId}/retry")
    public R<DifyRunExecutionResponse> retryRun(@RequestHeader("X-Workspace-Id") long workspaceId,
                                                @PathVariable long runId) {
        return R.ok(workflowService.retryRunFromFailedNode(workspaceId, runId));
    }

    @Operation(summary = "Export Dify DSL 0.6.0")
    @PostMapping("/{id}/export")
    public R<String> export(@RequestHeader("X-Workspace-Id") long workspaceId,
                            @PathVariable long id) {
        return R.ok(workflowService.exportWorkflow(workspaceId, id));
    }

    @Operation(summary = "Debug a single node (step 10)")
    @PostMapping("/{id}/nodes/{nodeId}/debug")
    public R<?> debugNode(@PathVariable long id, @PathVariable String nodeId) {
        return NOT_IMPLEMENTED;
    }

    @Operation(summary = "List workspace model mappings")
    @GetMapping("/model-mappings")
    public R<List<DifyModelMappingEntity>> listModelMappings(
            @RequestHeader("X-Workspace-Id") long workspaceId) {
        return R.ok(workflowService.listModelMappings(workspaceId));
    }

    @Operation(summary = "Upsert a workspace model mapping")
    @PostMapping("/model-mappings")
    public R<DifyModelMappingEntity> upsertModelMapping(
            @RequestHeader("X-Workspace-Id") long workspaceId,
            @RequestBody DifyModelMappingRequest request) {
        return R.ok(workflowService.upsertModelMapping(workspaceId, request));
    }

    // 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：新增调试文件上传端点，返回服务端绝对路径供 file 类型开始变量提供给下游节点；代码来源：AI生成
    @Operation(summary = "上传 Dify 工作流调试文件并返回服务端绝对路径")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<DifyFileUploadResponse> uploadFile(@RequestHeader("X-Workspace-Id") long workspaceId,
                                                @RequestPart("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return R.fail("上传文件不能为空");
        }
        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "file";
        String safeFilename = Path.of(originalFilename).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
        Path writeDir = uploadLocationResolver.resolveUploadRoot(workspaceId, null)
                .resolve("dify-workflow")
                .resolve(String.valueOf(workspaceId))
                .resolve(LocalDate.now().toString());
        Files.createDirectories(writeDir);
        Path target = writeDir.resolve(System.currentTimeMillis() + "_" + safeFilename);
        file.transferTo(target);
        log.info("Dify workflow debug file uploaded: workspaceId={}, file={}", workspaceId, target);

        DifyFileUploadResponse response = new DifyFileUploadResponse();
        response.setFileName(originalFilename);
        response.setPath(target.toAbsolutePath().normalize().toString());
        response.setSize(file.getSize());
        response.setContentType(file.getContentType());
        return R.ok(response);
    }

    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：在请求线程解析公共 baseUrl，供异步专家节点生成绝对下载链接；代码来源：AI生成
    private String resolveRequestBaseUrl() {
        try {
            return ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        } catch (Exception e) {
            return null;
        }
    }
}
