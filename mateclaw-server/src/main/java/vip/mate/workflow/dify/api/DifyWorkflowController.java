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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vip.mate.common.result.R;
import vip.mate.workflow.dify.api.dto.DifyModelMappingRequest;
import vip.mate.workflow.dify.api.dto.DifyPublishRequest;
import vip.mate.workflow.dify.api.dto.DifyPublishResult;
import vip.mate.workflow.dify.api.dto.DifyPublishedWorkflow;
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
import vip.mate.workspace.core.annotation.RequireWorkspaceRole;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Dify 兼容工作流 REST 入口，与现有 /api/v1/workflows 完全隔离。 */
@Tag(name = "Dify 兼容工作流")
@RestController
@ConditionalOnProperty(name = "mateclaw.dify-workflow.enabled", havingValue = "true", matchIfMissing = true)
@RequestMapping("/api/v1/dify/workflows")
@RequiredArgsConstructor
public class DifyWorkflowController {

    private static final R<?> NOT_IMPLEMENTED = R.fail(501, "该端点将在后续步骤实现");

    private final DifyWorkflowService workflowService;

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
}
