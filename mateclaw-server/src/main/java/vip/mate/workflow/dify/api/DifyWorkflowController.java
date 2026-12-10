package vip.mate.workflow.dify.api;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 兼容工作流独立 API 骨架；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:08:06.344Z；修改原因/内容：第3步接通编译诊断与 DSL 导出端点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T04:30:58.636Z；修改原因/内容：第11步接通运行、中止、失败点重跑与运行查询端点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T05:50:29.348Z；修改原因/内容：第12步增加灰度配置开关；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T06:10:54.243Z；修改原因/内容：接通创建、复制、删除、覆盖导入与元数据更新端点；代码来源：AI生成

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vip.mate.common.result.R;
import vip.mate.workflow.dify.api.dto.DifyModelMappingRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowCreateRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowMetaRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowDraftRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowImportRequest;
import vip.mate.workflow.dify.api.dto.DifyRunExecutionResponse;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunRequest;
import vip.mate.workflow.dify.dto.DifyImportResult;
import vip.mate.workflow.dify.model.DifyModelMappingEntity;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.service.DifyWorkflowService;
import vip.mate.workspace.core.annotation.RequireWorkspaceRole;

import java.util.List;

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
    @RequireWorkspaceRole("admin")
    public R<List<DifyWorkflowEntity>> list(@RequestHeader("X-Workspace-Id") long workspaceId) {
        return R.ok(workflowService.listByWorkspace(workspaceId));
    }

    @Operation(summary = "Get a Dify workflow by id")
    @GetMapping("/{id}")
    @RequireWorkspaceRole("admin")
    public R<DifyWorkflowEntity> get(@RequestHeader("X-Workspace-Id") long workspaceId,
                                     @PathVariable long id) {
        return R.ok(workflowService.getById(workspaceId, id));
    }

    @Operation(summary = "Create a blank Dify workflow")
    @PostMapping
    @RequireWorkspaceRole("admin")
    public R<DifyWorkflowEntity> create(@RequestHeader("X-Workspace-Id") long workspaceId,
                                        @RequestBody DifyWorkflowCreateRequest request) {
        return R.ok(workflowService.create(workspaceId, request));
    }

    @Operation(summary = "Update Dify workflow name and description")
    @PutMapping("/{id}/meta")
    @RequireWorkspaceRole("admin")
    public R<DifyWorkflowEntity> updateMeta(@RequestHeader("X-Workspace-Id") long workspaceId,
                                            @PathVariable long id,
                                            @RequestBody DifyWorkflowMetaRequest request) {
        return R.ok(workflowService.updateMetadata(workspaceId, id, request));
    }

    @Operation(summary = "Duplicate a Dify workflow")
    @PostMapping("/{id}/copy")
    @RequireWorkspaceRole("admin")
    public R<DifyWorkflowEntity> copy(@RequestHeader("X-Workspace-Id") long workspaceId,
                                      @PathVariable long id,
                                      @RequestBody(required = false) DifyWorkflowMetaRequest request) {
        return R.ok(workflowService.copy(workspaceId, id, request));
    }

    @Operation(summary = "Delete a Dify workflow")
    @DeleteMapping("/{id}")
    @RequireWorkspaceRole("admin")
    public R<?> delete(@RequestHeader("X-Workspace-Id") long workspaceId,
                       @PathVariable long id) {
        workflowService.delete(workspaceId, id);
        return R.ok();
    }

    @Operation(summary = "Import raw Dify DSL into an existing workflow")
    @PostMapping("/{id}/import")
    @RequireWorkspaceRole("admin")
    public R<DifyWorkflowEntity> importInto(@RequestHeader("X-Workspace-Id") long workspaceId,
                                            @PathVariable long id,
                                            @RequestBody DifyWorkflowImportRequest request) {
        return R.ok(workflowService.importInto(workspaceId, id, request.getYaml()));
    }

    @Operation(summary = "Import raw Dify DSL (0.3.1-0.6.0)")
    @PostMapping("/import")
    @RequireWorkspaceRole("admin")
    public R<DifyWorkflowEntity> importWorkflow(@RequestHeader("X-Workspace-Id") long workspaceId,
                                                @RequestBody DifyWorkflowImportRequest request) {
        return R.ok(workflowService.importDraft(workspaceId, request));
    }

    @Operation(summary = "Save Dify workflow draft")
    @PutMapping("/{id}/draft")
    @RequireWorkspaceRole("admin")
    public R<DifyWorkflowEntity> saveDraft(@RequestHeader("X-Workspace-Id") long workspaceId,
                                           @PathVariable long id,
                                           @RequestBody DifyWorkflowDraftRequest request) {
        return R.ok(workflowService.saveDraft(workspaceId, id, request));
    }

    @Operation(summary = "Compile a Dify workflow and return diagnostics")
    @PostMapping("/{id}/compile")
    @RequireWorkspaceRole("admin")
    public R<DifyImportResult> compile(@RequestHeader("X-Workspace-Id") long workspaceId,
                                       @PathVariable long id) {
        return R.ok(workflowService.compileDraft(workspaceId, id));
    }

    @Operation(summary = "Publish a Dify workflow (step 3)")
    @PostMapping("/{id}/publish")
    @RequireWorkspaceRole("admin")
    public R<?> publish(@PathVariable long id) {
        return NOT_IMPLEMENTED;
    }

    @Operation(summary = "Run a Dify workflow")
    @PostMapping("/{id}/runs")
    @RequireWorkspaceRole("admin")
    public R<DifyRunExecutionResponse> run(@RequestHeader("X-Workspace-Id") long workspaceId,
                                           @PathVariable long id,
                                           @RequestBody(required = false) DifyWorkflowRunRequest request) {
        return R.ok(workflowService.startRun(workspaceId, id,
                request == null ? new DifyWorkflowRunRequest() : request));
    }

    @Operation(summary = "Get a Dify workflow run")
    @GetMapping("/runs/{runId}")
    @RequireWorkspaceRole("admin")
    public R<DifyRunExecutionResponse> getRun(@RequestHeader("X-Workspace-Id") long workspaceId,
                                              @PathVariable long runId) {
        return R.ok(workflowService.getRun(workspaceId, runId));
    }

    @Operation(summary = "Abort a Dify workflow run")
    @PostMapping("/runs/{runId}/abort")
    @RequireWorkspaceRole("admin")
    public R<DifyRunExecutionResponse> abortRun(@RequestHeader("X-Workspace-Id") long workspaceId,
                                                @PathVariable long runId) {
        return R.ok(workflowService.abortRun(workspaceId, runId));
    }

    @Operation(summary = "Retry a Dify workflow run from its failed node")
    @PostMapping("/runs/{runId}/retry")
    @RequireWorkspaceRole("admin")
    public R<DifyRunExecutionResponse> retryRun(@RequestHeader("X-Workspace-Id") long workspaceId,
                                                @PathVariable long runId) {
        return R.ok(workflowService.retryRunFromFailedNode(workspaceId, runId));
    }

    @Operation(summary = "Export Dify DSL 0.6.0")
    @PostMapping("/{id}/export")
    @RequireWorkspaceRole("admin")
    public R<String> export(@RequestHeader("X-Workspace-Id") long workspaceId,
                            @PathVariable long id) {
        return R.ok(workflowService.exportWorkflow(workspaceId, id));
    }

    @Operation(summary = "Debug a single node (step 10)")
    @PostMapping("/{id}/nodes/{nodeId}/debug")
    @RequireWorkspaceRole("admin")
    public R<?> debugNode(@PathVariable long id, @PathVariable String nodeId) {
        return NOT_IMPLEMENTED;
    }

    @Operation(summary = "List workspace model mappings")
    @GetMapping("/model-mappings")
    @RequireWorkspaceRole("admin")
    public R<List<DifyModelMappingEntity>> listModelMappings(
            @RequestHeader("X-Workspace-Id") long workspaceId) {
        return R.ok(workflowService.listModelMappings(workspaceId));
    }

    @Operation(summary = "Upsert a workspace model mapping")
    @PostMapping("/model-mappings")
    @RequireWorkspaceRole("admin")
    public R<DifyModelMappingEntity> upsertModelMapping(
            @RequestHeader("X-Workspace-Id") long workspaceId,
            @RequestBody DifyModelMappingRequest request) {
        return R.ok(workflowService.upsertModelMapping(workspaceId, request));
    }
}
