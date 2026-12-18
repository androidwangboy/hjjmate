package vip.mate.workflow.dify.service;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步定义 Dify 工作流服务接口；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:08:06.344Z；修改原因/内容：第3步增加导入预览、编译诊断与 DSL 导出方法；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:11:58.367Z；修改原因/内容：修正 DifyImportResult 的包路径；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T04:29:28.588Z；修改原因/内容：第11步增加运行、中止、失败点重跑与运行查询；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T06:10:54.243Z；修改原因/内容：增加创建、复制、删除、覆盖导入与元数据更新方法；代码来源：AI生成

// 修改人:祝奔；时间：2026-12-14T09:12:48.000Z；修改原因/内容：修正 IPage 导入路径为 core.metadata；代码来源：AI生成
import com.baomidou.mybatisplus.core.metadata.IPage;
import vip.mate.workflow.dify.api.dto.DifyPublishResult;
import vip.mate.workflow.dify.api.dto.DifyPublishedWorkflow;
import vip.mate.workflow.dify.api.dto.DifyRunExecutionResponse;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunSummary;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRevisionSummary;
import vip.mate.workflow.dify.api.dto.DifyWorkflowCreateRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowMetaRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowDraftRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowImportRequest;
import vip.mate.workflow.dify.dto.DifyImportResult;
import vip.mate.workflow.dify.api.dto.DifyModelMappingRequest;
import vip.mate.workflow.dify.model.DifyModelMappingEntity;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：引入节点事件回调，供流式运行在执行图上广播节点与正文增量；代码来源：AI生成
import vip.mate.workflow.dify.stream.DifyNodeEventSink;

import java.time.LocalDate;
import java.util.List;

public interface DifyWorkflowService {

    List<DifyWorkflowEntity> listByWorkspace(long workspaceId);

    DifyWorkflowEntity getById(long workspaceId, long id);

    /** 创建一个空白工作流，草稿为可继续添加节点的空图。 */
    DifyWorkflowEntity create(long workspaceId, DifyWorkflowCreateRequest request);

    /** 复制工作流（含草稿），自动避开名称唯一约束。 */
    DifyWorkflowEntity copy(long workspaceId, long id, DifyWorkflowMetaRequest request);

    /** 软删除工作流。 */
    void delete(long workspaceId, long id);

    /** 用原始 DSL 覆盖已有工作流的草稿，保留其名称与描述。 */
    DifyWorkflowEntity importInto(long workspaceId, long id, String yaml);

    /** 更新名称与描述。 */
    DifyWorkflowEntity updateMetadata(long workspaceId, long id, DifyWorkflowMetaRequest request);

    /** 导入原始 DSL，返回归一化图与诊断，由调用方决定是否持久化。 */
    DifyImportResult importWorkflow(long workspaceId, String yaml);

    /** 导入并持久化草稿：draftJson 存归一化图，诊断嵌入 _importDiagnostics。 */
    DifyWorkflowEntity importDraft(long workspaceId, DifyWorkflowImportRequest request);

    DifyWorkflowEntity saveDraft(long workspaceId, long id, DifyWorkflowDraftRequest request);

    /** 重新校验草稿并返回诊断列表。 */
    DifyImportResult compileDraft(long workspaceId, long id);

    // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：增加发布、查询已发布快照与调试运行接口，隔离草稿与发布版本；代码来源：AI生成
    /** 编译草稿并固化为不可变发布修订；草稿保留，发布后仍可继续编辑。 */
    DifyPublishResult publish(long workspaceId, long id, String note);

    /** 查询当前生效的发布快照；从未发布时返回 null。 */
    DifyPublishedWorkflow getPublished(long workspaceId, long id);

    // 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：增加发布版本历史分页、详情图与按版本导出 DSL 方法；代码来源：AI生成
    /** 发布版本历史，按版本号倒序分页。 */
    IPage<DifyWorkflowRevisionSummary> listRevisions(long workspaceId, long workflowId, int page, int size);

    /** 查询指定发布修订的图 JSON，用于画布回显；校验工作区归属。 */
    String getRevisionGraph(long workspaceId, long revisionId);

    /** 按指定发布修订导出 DSL 0.6.0。 */
    String exportRevision(long workspaceId, long revisionId);

    /** 按归一化图导出 DSL 0.6.0。 */
    String exportWorkflow(long workspaceId, long id);

    DifyModelMappingEntity upsertModelMapping(long workspaceId, DifyModelMappingRequest request);

    List<DifyModelMappingEntity> listModelMappings(long workspaceId);

    /** 正式运行：只执行最新发布快照，从未发布时拒绝。 */
    DifyRunExecutionResponse startRun(long workspaceId, long workflowId, DifyWorkflowRunRequest request);

    /** 调试运行：执行当前草稿，与已发布版本隔离。 */
    DifyRunExecutionResponse startDebugRun(long workspaceId, long workflowId, DifyWorkflowRunRequest request);

    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：新增流式运行的短事务准备与异步执行接口，拆分长事务并注入节点事件回调；代码来源：AI生成
    /** 流式正式运行的准备阶段：短事务创建 RUNNING 运行行并固化输入快照，立即返回 runId。 */
    DifyRunExecutionResponse prepareRun(long workspaceId, long workflowId, DifyWorkflowRunRequest request);

    /** 流式调试运行的准备阶段：取当前草稿，短事务创建 RUNNING 运行行并返回 runId。 */
    DifyRunExecutionResponse prepareDebugRun(long workspaceId, long workflowId, DifyWorkflowRunRequest request);

    /** 在已准备的运行上执行图、落节点轨迹与终态；由异步线程调用，事件经 sink 广播。 */
    DifyRunExecutionResponse executeStreamRun(long workspaceId, long runId, DifyNodeEventSink sink,
                                              String username, String baseUrl);

    /** 中止运行（流式运行时通过注册表发送协作式停止信号）。 */
    DifyRunExecutionResponse abortRun(long workspaceId, long runId);

    /** 从上次失败节点重跑。 */
    DifyRunExecutionResponse retryRunFromFailedNode(long workspaceId, long runId);

    /** 查询运行记录与节点轨迹。 */
    DifyRunExecutionResponse getRun(long workspaceId, long runId);

    // 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：增加按工作流查询运行记录列表接口；代码来源：AI生成
    // 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：运行记录查询增加起止日期过滤参数；代码来源：AI生成
    // 修改人:祝奔；时间：2026-12-14T09:08:39.000Z；修改原因/内容：运行记录改为分页查询，每页条数上限 100；代码来源：AI生成
    /** 查询工作流的运行记录摘要；runType 为 DEBUG/PUBLISHED，为空表示不过滤；startDate/endDate 按开始时间闭区间过滤，为空表示不过滤。 */
    IPage<DifyWorkflowRunSummary> listRuns(long workspaceId, long workflowId, String runType,
                                            LocalDate startDate, LocalDate endDate, int page, int size);
}
