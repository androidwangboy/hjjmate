package vip.mate.workflow.dify.service;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步实现 Dify 工作流基础持久化服务；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:08:06.344Z；修改原因/内容：第3步接入 DSL 导入器、校验器与导出器；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T04:30:10.344Z；修改原因/内容：第11步接入运行持久化、中止、重跑与会话变量写回；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T04:36:25.811Z；修改原因/内容：首次运行草稿时自动创建修订快照以满足 revision_id 非空约束；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T06:10:54.243Z；修改原因/内容：实现创建、复制、软删除、覆盖导入、元数据更新并记录最后修改人；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T01:46:58.991Z；修改原因/内容：注入专家调用端口，供 Dify 工作流注册 agent 节点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：注入 MCP 调用端口，供 Dify 工作流注册 mcp 节点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：实现草稿与发布版本隔离：发布生成不可变修订，正式运行取发布快照、调试运行取草稿；代码来源：AI生成

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：中止待审批运行时需按条件更新暂停行状态；代码来源：AI生成
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
// 修改人:祝奔；时间：2026-12-14T09:12:48.000Z；修改原因/内容：修正 IPage 导入路径为 core.metadata；代码来源：AI生成
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vip.mate.workflow.dify.api.dto.DifyModelMappingRequest;
import vip.mate.workflow.dify.api.dto.DifyPublishResult;
import vip.mate.workflow.dify.api.dto.DifyPublishedWorkflow;
import vip.mate.workflow.dify.api.dto.DifyRunExecutionResponse;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunSummary;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRevisionSummary;
import vip.mate.workflow.dify.api.dto.DifyWorkflowCreateRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowMetaRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowDraftRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowImportRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunRequest;
import vip.mate.workflow.dify.dto.DifyImportDiagnostic;
import vip.mate.workflow.dify.dto.DifyImportResult;
import vip.mate.workflow.dify.model.*;
import vip.mate.workflow.dify.parser.DifyDslExporter;
import vip.mate.workflow.dify.parser.DifyDslImporter;
import vip.mate.workflow.dify.parser.DifyGraphValidator;
import vip.mate.workflow.dify.repository.*;
import vip.mate.workflow.dify.runtime.*;
import vip.mate.workflow.dify.runtime.nodes.DifyNodeRegistries;
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：引入节点事件回调与短事务模板，支撑流式运行；代码来源：AI生成
import vip.mate.workflow.dify.stream.DifyNodeEventSink;
import vip.mate.workflow.runtime.PayloadStore;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
// 修改人:祝奔；时间：2026-12-16T02:59:06.415Z；修改原因/内容：编译草稿时实时重算模型映射诊断，需 Optional/Set；代码来源：AI生成
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DefaultDifyWorkflowService implements DifyWorkflowService {

    private final DifyWorkflowMapper workflowMapper;
    private final DifyModelMappingMapper modelMappingMapper;
    private final DifyDslImporter difyDslImporter;
    private final DifyDslExporter difyDslExporter;
    private final ObjectMapper objectMapper;
    private final DifyWorkflowRunMapper runMapper;
    private final DifyWorkflowRevisionMapper revisionMapper;
    private final DifyNodeExecutionMapper nodeExecutionMapper;
    private final DifyConversationStateMapper conversationStateMapper;
    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：注入暂停状态 Mapper，人工审批挂起时落暂停行；代码来源：AI生成
    private final DifyPauseStateMapper pauseStateMapper;
    private final PayloadStore payloadStore;
    private final DifyLlmPort llmPort;
    private final DifyHttpPort httpPort;
    private final DifyCodeExecutorPort codeExecutorPort;
    private final DifyModelMappingPort modelMappingPort;
    private final DifyAgentPort agentPort;
    // 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：注入知识检索端口用于构建含知识检索节点的运行时注册表；代码来源：AI生成
    private final DifyKnowledgeRetrievalPort knowledgeRetrievalPort;
    // 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：注入 MCP 调用端口用于构建含 mcp 节点的运行时注册表；代码来源：AI生成
    private final DifyMcpPort mcpPort;
    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：注入事务管理器，用短事务拆分运行准备与结果落盘，避免长事务挂在流式执行上；代码来源：AI生成
    private final PlatformTransactionManager transactionManager;
    // 修改人:祝奔；时间：2026-12-25T01:45:09.264Z；修改原因/内容：注入专家-工作流递归环检测器，供 compileDraft 给出环诊断；代码来源：AI生成
    private final DifyWorkflowCycleDetector cycleDetector;

    private record PreparedRun(DifyWorkflowRunEntity run, DifyRunContext context) {
    }

    private TransactionTemplate transactionTemplate() {
        return new TransactionTemplate(transactionManager);
    }

    @Override
    public List<DifyWorkflowEntity> listByWorkspace(long workspaceId) {
        return workflowMapper.selectList(new LambdaQueryWrapper<DifyWorkflowEntity>()
                .eq(DifyWorkflowEntity::getWorkspaceId, workspaceId)
                .and(w -> w.isNull(DifyWorkflowEntity::getDeleted)
                        .or().eq(DifyWorkflowEntity::getDeleted, 0))
                .orderByDesc(DifyWorkflowEntity::getUpdateTime, DifyWorkflowEntity::getId));
    }

    @Override
    public DifyWorkflowEntity getById(long workspaceId, long id) {
        return workflowMapper.selectOne(new LambdaQueryWrapper<DifyWorkflowEntity>()
                .eq(DifyWorkflowEntity::getWorkspaceId, workspaceId)
                .eq(DifyWorkflowEntity::getId, id)
                .and(w -> w.isNull(DifyWorkflowEntity::getDeleted)
                        .or().eq(DifyWorkflowEntity::getDeleted, 0)));
    }

    @Override
    @Transactional
    public DifyWorkflowEntity create(long workspaceId, DifyWorkflowCreateRequest request) {
        DifyWorkflowCreateRequest payload = request == null ? new DifyWorkflowCreateRequest() : request;
        String name = requireName(payload.getName());
        requireUniqueName(workspaceId, name, null);
        DifyWorkflowEntity entity = new DifyWorkflowEntity();
        entity.setWorkspaceId(workspaceId);
        entity.setName(name);
        entity.setDescription(trimToNull(payload.getDescription()));
        // 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：创建工作流时写入可选图标；代码来源：AI生成
        entity.setIcon(trimToNull(payload.getIcon()));
        entity.setMode(normalizeMode(payload.getMode()));
        entity.setDraftJson("{}");
        entity.setStatus("DRAFT");
        entity.setDirty(1);
        entity.setDeleted(0);
        entity.setUpdatedBy(currentUsername());
        workflowMapper.insert(entity);
        return entity;
    }

    @Override
    @Transactional
    public DifyWorkflowEntity copy(long workspaceId, long id, DifyWorkflowMetaRequest request) {
        DifyWorkflowEntity source = requireWorkflow(workspaceId, id);
        String requestedName = request == null ? null : request.getName();
        String name = requestedName == null || requestedName.isBlank()
                ? uniqueCopyName(workspaceId, source.getName()) : requestedName.trim();
        requireUniqueName(workspaceId, name, null);

        DifyWorkflowEntity copy = new DifyWorkflowEntity();
        copy.setWorkspaceId(workspaceId);
        copy.setName(name);
        copy.setDescription(request != null && request.getDescription() != null
                ? request.getDescription() : source.getDescription());
        // 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：复制工作流时继承原图标；代码来源：AI生成
        copy.setIcon(source.getIcon());
        copy.setMode(source.getMode());
        copy.setDraftJson(source.getDraftJson());
        copy.setImportedDslVersion(source.getImportedDslVersion());
        // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：副本只继承草稿，不继承发布指针与发布状态；代码来源：AI生成
        copy.setStatus("DRAFT");
        copy.setDirty(1);
        copy.setLatestRevisionId(null);
        copy.setPublishTime(null);
        copy.setDeleted(0);
        copy.setUpdatedBy(currentUsername());
        workflowMapper.insert(copy);
        return copy;
    }

    @Override
    @Transactional
    public void delete(long workspaceId, long id) {
        DifyWorkflowEntity entity = requireWorkflow(workspaceId, id);
        // 唯一索引包含 deleted；改名后再软删，避免同名删除行阻塞后续创建。
        String name = entity.getName() == null ? "workflow" : entity.getName();
        entity.setName(name.substring(0, Math.min(name.length(), 100)) + "#" + entity.getId());
        entity.setDeleted(1);
        entity.setUpdatedBy(currentUsername());
        workflowMapper.updateById(entity);
    }

    @Override
    @Transactional
    public DifyWorkflowEntity importInto(long workspaceId, long id, String yaml) {
        DifyWorkflowEntity entity = requireWorkflow(workspaceId, id);
        DifyImportResult imported = difyDslImporter.importDsl(yaml, workspaceId);
        ObjectNode graph;
        try {
            graph = (ObjectNode) objectMapper.readTree(imported.graphJson());
        } catch (Exception e) {
            throw new IllegalArgumentException("归一化图 JSON 解析失败", e);
        }
        graph.set("_importDiagnostics", objectMapper.valueToTree(imported.diagnostics()));
        entity.setDraftJson(graph.toString());
        entity.setMode(imported.mode());
        entity.setImportedDslVersion(imported.importedVersion());
        // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：覆盖导入只更新草稿并标记未发布，不影响已发布快照；代码来源：AI生成
        entity.setDirty(1);
        entity.setUpdatedBy(currentUsername());
        workflowMapper.updateById(entity);
        return entity;
    }

    @Override
    @Transactional
    public DifyWorkflowEntity updateMetadata(long workspaceId, long id, DifyWorkflowMetaRequest request) {
        DifyWorkflowEntity entity = requireWorkflow(workspaceId, id);
        if (request == null) return entity;
        if (request.getName() != null && !request.getName().isBlank()) {
            String name = request.getName().trim();
            requireUniqueName(workspaceId, name, id);
            entity.setName(name);
        }
        if (request.getDescription() != null) entity.setDescription(trimToNull(request.getDescription()));
        // 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：元数据编辑支持更新图标，传空串清除图标；代码来源：AI生成
        if (request.getIcon() != null) entity.setIcon(trimToNull(request.getIcon()));
        entity.setUpdatedBy(currentUsername());
        workflowMapper.updateById(entity);
        return entity;
    }

    @Override
    public DifyImportResult importWorkflow(long workspaceId, String yaml) {
        return difyDslImporter.importDsl(yaml, workspaceId);
    }

    @Override
    @Transactional
    public DifyWorkflowEntity importDraft(long workspaceId, DifyWorkflowImportRequest request) {
        DifyImportResult imported = difyDslImporter.importDsl(request.getYaml(), workspaceId);
        ObjectNode graph;
        try {
            graph = (ObjectNode) objectMapper.readTree(imported.graphJson());
        } catch (Exception e) {
            throw new IllegalArgumentException("归一化图 JSON 解析失败", e);
        }
        graph.set("_importDiagnostics", objectMapper.valueToTree(imported.diagnostics()));

        DifyWorkflowEntity entity = new DifyWorkflowEntity();
        entity.setWorkspaceId(workspaceId);
        entity.setName(request.getName() == null || request.getName().isBlank()
                ? imported.appName() : request.getName());
        entity.setMode(imported.mode());
        entity.setDraftJson(graph.toString());
        entity.setImportedDslVersion(imported.importedVersion());
        // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：导入的工作流初始为草稿且未发布；代码来源：AI生成
        entity.setStatus("DRAFT");
        entity.setDirty(1);
        entity.setDeleted(0);
        entity.setUpdatedBy(currentUsername());
        workflowMapper.insert(entity);
        return entity;
    }

    @Override
    public DifyImportResult compileDraft(long workspaceId, long id) {
        DifyWorkflowEntity entity = getById(workspaceId, id);
        if (entity == null) {
            throw new IllegalArgumentException("Dify 工作流不存在: " + id);
        }
        try {
            ObjectNode graph = (ObjectNode) objectMapper.readTree(entity.getDraftJson());
            //DifyImportResult difyImportResult = difyDslImporter.importDsl(entity.getDraftJson(), workspaceId);
            List<DifyImportDiagnostic> diagnostics = new ArrayList<>();
            /* JsonNode stored = graph.path("_importDiagnostics");
            if (stored.isArray()) {
                for (JsonNode item : stored) {
                    String code = item.path("code").asText("");
                    // 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：知识检索节点已支持，忽略历史草稿中遗留的“不支持节点”诊断；代码来源：AI生成
                    if (DifyImportDiagnostic.UNSUPPORTED_NODE.equals(code)
                            && "knowledge-retrieval".equals(item.path("nodeType").asText(null))) continue;
                    // 修改人:祝奔；时间：2026-12-16T02:59:06.415Z；修改原因/内容：模型/MCP 映射诊断会随用户编辑变化，跳过导入期快照，改为按当前草稿实时重算；代码来源：AI生成
                    if (isLiveRevalidatedDiagnostic(code)) continue;
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.valueOf(item.path("severity").asText("ERROR")),
                            code,
                            item.path("nodeId").asText(null),
                            item.path("nodeType").asText(null),
                            item.path("field").asText(null),
                            item.path("message").asText("")));
                }
            } */
            JsonNode workflowGraph = graph.path("workflow").path("graph");
            if (workflowGraph.isObject()) {
                DifyGraphValidator.validate(workflowGraph, entity.getMode(), diagnostics);
                // 修改人:祝奔；时间：2026-12-16T02:59:06.415Z；修改原因/内容：编译阶段按当前草稿重新校验模型映射，模型修正后不再残留旧诊断；代码来源：AI生成
                validateModelMappings(workflowGraph, workspaceId, diagnostics);
                // 修改人:祝奔；时间：2026-12-17T04:46:41.455Z；修改原因/内容：编译诊断按 nodeId 回填节点标题，前端与日志可直接展示可读名称；代码来源：AI生成
                diagnostics = fillNodeTitles(diagnostics, collectNodeTitles(workflowGraph));
                // 修改人:祝奔；时间：2026-12-25T01:45:09.264Z；修改原因/内容：编译草稿时检测专家-工作流递归环，以 WARNING 给出环路径但不阻断调试；代码来源：AI生成
                String cycle = cycleDetector.detectCycleFrom(workspaceId, id, entity.getDraftJson());
                if (cycle != null) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.WARNING,
                            DifyImportDiagnostic.DIFY_WORKFLOW_CYCLE,
                            null, "agent", "agent_id",
                            "检测到专家-工作流循环调用：" + cycle + "，运行将形成死循环"));
                }
            }
            return new DifyImportResult(
                    entity.getDraftJson(), entity.getName(), entity.getMode(),
                    entity.getImportedDslVersion(), DifyDslImporter.TARGET_DSL_VERSION, diagnostics);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("编译草稿失败", e);
        }
    }

    // 修改人:祝奔；时间：2026-12-16T02:59:06.415Z；修改原因/内容：编译期诊断实时化：标记可随编辑变化而需重算的导入期诊断码，并按当前草稿重跑模型映射校验；代码来源：AI生成
    // 修改人:祝奔；时间：2026-12-17T04:46:41.455Z；修改原因/内容：收集归一化图中节点 id 到展示标题的映射，标题缺失时回退节点 id；代码来源：AI生成
    private static Map<String, String> collectNodeTitles(JsonNode graph) {
        Map<String, String> titles = new LinkedHashMap<>();
        JsonNode nodes = graph.path("nodes");
        if (!nodes.isArray()) return titles;
        for (JsonNode node : nodes) {
            String id = node.path("id").asText("");
            if (id.isBlank()) continue;
            String title = node.path("data").path("title").asText("");
            if (title.isBlank()) title = node.path("title").asText("");
            titles.put(id, title.isBlank() ? id : title);
        }
        return titles;
    }

    // 修改人:祝奔；时间：2026-12-17T04:46:41.455Z；修改原因/内容：按 nodeId 为诊断回填节点标题，匹配不到节点时保持原诊断；代码来源：AI生成
    private static List<DifyImportDiagnostic> fillNodeTitles(
            List<DifyImportDiagnostic> diagnostics, Map<String, String> titleByNodeId) {
        List<DifyImportDiagnostic> enriched = new ArrayList<>(diagnostics.size());
        for (DifyImportDiagnostic diagnostic : diagnostics) {
            String title = diagnostic.nodeId() == null ? null : titleByNodeId.get(diagnostic.nodeId());
            enriched.add(title == null ? diagnostic : diagnostic.withNodeTitle(title));
        }
        return enriched;
    }

    /** 这些诊断依赖可编辑的模型/MCP 配置，导入期快照会过期，编译时须跳过并按当前图重新生成。 */
    private static boolean isLiveRevalidatedDiagnostic(String code) {
        return DifyImportDiagnostic.MODEL_MAPPING_MISSING.equals(code)
                || DifyImportDiagnostic.MCP_TOOL_MAPPING_MISSING.equals(code);
    }

    /** 按当前草稿的 LLM 类节点实时校验模型映射，替代过期的导入期快照诊断。 */
    private void validateModelMappings(JsonNode graph, long workspaceId,
                                       List<DifyImportDiagnostic> diagnostics) {
        JsonNode nodes = graph.path("nodes");
        if (!nodes.isArray()) return;
        Set<String> modelTypes = Set.of("llm", "question-classifier", "parameter-extractor");
        for (JsonNode node : nodes) {
            if (!node.isObject()) continue;
            String nodeId = node.path("id").asText("");
            JsonNode data = node.path("data");
            String type = data.path("type").asText("");
            if (!modelTypes.contains(type)) continue;
            JsonNode model = data.path("model");
            String provider = model.path("provider").asText("");
            String modelName = model.path("name").asText("");
            if (provider.isBlank()) continue;
            Optional<DifyModelMappingPort.ResolvedModel> resolved =
                    modelMappingPort.resolve(workspaceId, provider, modelName);
            if (resolved.isEmpty()) {
                diagnostics.add(new DifyImportDiagnostic(
                        DifyImportDiagnostic.Severity.ERROR,
                        DifyImportDiagnostic.MODEL_MAPPING_MISSING,
                        nodeId, type, "data.model",
                        "模型 " + provider + "/" + modelName + " 未映射到工作区模型配置"));
            } else if (resolved.get().providerId() == null || resolved.get().modelId() == null) {
                diagnostics.add(new DifyImportDiagnostic(
                        DifyImportDiagnostic.Severity.ERROR,
                        DifyImportDiagnostic.MODEL_MAPPING_MISSING,
                        nodeId, type, "data.model",
                        "模型 " + provider + "/" + modelName + " 映射不完整"));
            }
        }
    }

    // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：实现发布：行锁串行化、编译校验、生成不可变修订并前移发布指针，草稿保留；代码来源：AI生成
    @Override
    @Transactional
    public DifyPublishResult publish(long workspaceId, long id, String note) {
        DifyWorkflowEntity workflow = workflowMapper.selectByIdForUpdate(id);
        if (workflow == null || workflow.getWorkspaceId() == null
                || workflow.getWorkspaceId() != workspaceId
                || (workflow.getDeleted() != null && workflow.getDeleted() != 0)) {
            throw new IllegalArgumentException("Dify 工作流不存在: " + id);
        }
        String draft = workflow.getDraftJson();
        if (draft == null || draft.isBlank() || "{}".equals(draft.trim())) {
            throw new IllegalStateException("Dify 工作流没有可发布的草稿: " + id);
        }
        DifyImportResult compiled = compileDraft(workspaceId, id);
        if (!compiled.ok()) {
            DifyImportDiagnostic first = compiled.errors().get(0);
            throw new IllegalStateException("草稿编译未通过，无法发布: " + first);
        }

        int nextRevision = nextRevisionNumber(id);
        DifyWorkflowRevisionEntity revision = new DifyWorkflowRevisionEntity();
        revision.setWorkflowId(id);
        revision.setRevision(nextRevision);
        // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：发布快照剔除草稿中的临时诊断字段，只保留归一化图；代码来源：AI生成
        revision.setGraphJson(stripImportDiagnostics(draft));
        revision.setDslVersion(DifyDslImporter.TARGET_DSL_VERSION);
        revision.setImportedDslVersion(workflow.getImportedDslVersion());
        revision.setPublishedBy(currentUserId());
        revision.setPublishedNote(note == null || note.isBlank() ? null : note.trim());
        revisionMapper.insert(revision);

        LocalDateTime publishTime = LocalDateTime.now();
        workflow.setLatestRevisionId(revision.getId());
        workflow.setStatus("PUBLISHED");
        workflow.setDirty(0);
        workflow.setPublishTime(publishTime);
        workflow.setUpdatedBy(currentUsername());
        workflowMapper.updateById(workflow);
        return new DifyPublishResult(id, nextRevision, publishTime, revision.getPublishedBy());
    }

    // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：提供线上版本只读查询，从未发布时返回 null；代码来源：AI生成
    @Override
    public DifyPublishedWorkflow getPublished(long workspaceId, long id) {
        DifyWorkflowEntity workflow = getById(workspaceId, id);
        if (workflow == null || workflow.getLatestRevisionId() == null) return null;
        DifyWorkflowRevisionEntity revision = revisionMapper.selectById(workflow.getLatestRevisionId());
        if (revision == null || revision.getWorkflowId() == null || revision.getWorkflowId() != id) return null;
        return new DifyPublishedWorkflow(revision.getRevision(), revision.getGraphJson(),
                revision.getPublishedBy(), workflow.getPublishTime());
    }

    // 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：实现版本历史分页列表，按版本号倒序并标记当前线上版本；代码来源：AI生成
    @Override
    public IPage<DifyWorkflowRevisionSummary> listRevisions(long workspaceId, long workflowId, int page, int size) {
        DifyWorkflowEntity workflow = requireWorkflow(workspaceId, workflowId);
        Page<DifyWorkflowRevisionEntity> pageable = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        IPage<DifyWorkflowRevisionEntity> result = revisionMapper.selectPage(pageable,
                new LambdaQueryWrapper<DifyWorkflowRevisionEntity>()
                        .eq(DifyWorkflowRevisionEntity::getWorkflowId, workflowId)
                        .orderByDesc(DifyWorkflowRevisionEntity::getRevision));
        return result.convert(row -> new DifyWorkflowRevisionSummary(
                row.getId(), row.getRevision(), row.getCreateTime(), row.getPublishedBy(),
                row.getPublishedNote(), Objects.equals(row.getId(), workflow.getLatestRevisionId())));
    }

    // 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：实现版本详情图查询与按版本导出 DSL，均校验工作区归属；代码来源：AI生成
    @Override
    public String getRevisionGraph(long workspaceId, long revisionId) {
        return requireRevision(workspaceId, revisionId).getGraphJson();
    }

    @Override
    public String exportRevision(long workspaceId, long revisionId) {
        String graphJson = requireRevision(workspaceId, revisionId).getGraphJson();
        if (graphJson == null || graphJson.isBlank()) {
            throw new IllegalStateException("发布版本没有可导出的图: " + revisionId);
        }
        return difyDslExporter.export(graphJson);
    }

    private DifyWorkflowRevisionEntity requireRevision(long workspaceId, long revisionId) {
        DifyWorkflowRevisionEntity revision = revisionMapper.selectById(revisionId);
        if (revision == null || revision.getWorkflowId() == null) {
            throw new IllegalArgumentException("Dify 发布版本不存在: " + revisionId);
        }
        DifyWorkflowEntity workflow = workflowMapper.selectById(revision.getWorkflowId());
        if (workflow == null || workflow.getWorkspaceId() == null || workflow.getWorkspaceId() != workspaceId
                || (workflow.getDeleted() != null && workflow.getDeleted() != 0)) {
            throw new IllegalArgumentException("Dify 发布版本不存在: " + revisionId);
        }
        return revision;
    }

    private int nextRevisionNumber(long workflowId) {
        DifyWorkflowRevisionEntity max = revisionMapper.selectOne(new LambdaQueryWrapper<DifyWorkflowRevisionEntity>()
                .eq(DifyWorkflowRevisionEntity::getWorkflowId, workflowId)
                .orderByDesc(DifyWorkflowRevisionEntity::getRevision)
                .last("LIMIT 1"));
        return max == null ? 1 : max.getRevision() + 1;
    }

    private String stripImportDiagnostics(String graphJson) {
        try {
            JsonNode root = objectMapper.readTree(graphJson);
            if (root instanceof ObjectNode object) object.remove("_importDiagnostics");
            return root.toString();
        } catch (Exception e) {
            throw new IllegalStateException("发布图 JSON 解析失败", e);
        }
    }

    @Override
    public String exportWorkflow(long workspaceId, long id) {
        DifyWorkflowEntity entity = getById(workspaceId, id);
        if (entity == null) {
            throw new IllegalArgumentException("Dify 工作流不存在: " + id);
        }
        return difyDslExporter.export(entity.getDraftJson());
    }

    // 修改人:祝奔；时间：2026-12-14T06:24:39.104Z；修改原因/内容：保存草稿时按图内容判断是否真有未发布修改，避免调试/重复保存误报；代码来源：AI生成
    @Override
    @Transactional
    public DifyWorkflowEntity saveDraft(long workspaceId, long id, DifyWorkflowDraftRequest request) {
        DifyWorkflowEntity entity = getById(workspaceId, id);
        if (entity == null) {
            return null;
        }
        String incoming = request.getGraphJson();
        // 内容与当前生效版本一致时仅清除可能残留的脏标记，不改动草稿正文与最后修改人。
        if (sameGraphContent(graphBaseline(entity), incoming)) {
            if (!Integer.valueOf(0).equals(entity.getDirty())) {
                entity.setDirty(0);
                workflowMapper.updateById(entity);
            }
            return entity;
        }
        entity.setDraftJson(incoming);
        entity.setImportedDslVersion(request.getImportedDslVersion());
        entity.setDirty(1);
        entity.setUpdatedBy(currentUsername());
        workflowMapper.updateById(entity);
        return entity;
    }

    /** 已发布以线上修订图为基准，未发布则以当前草稿为基准。 */
    private String graphBaseline(DifyWorkflowEntity entity) {
        if (entity.getLatestRevisionId() != null) {
            DifyWorkflowRevisionEntity revision = revisionMapper.selectById(entity.getLatestRevisionId());
            if (revision != null && revision.getGraphJson() != null) return revision.getGraphJson();
        }
        return entity.getDraftJson();
    }

    /** 剔除瞬态诊断字段、补齐默认句柄后做结构化比较；键顺序与格式差异不影响结果。 */
    private boolean sameGraphContent(String left, String right) {
        if (left == null || right == null) return left == null && right == null;
        if (left.equals(right)) return true;
        try {
            return canonicalGraph(objectMapper.readTree(left)).equals(canonicalGraph(objectMapper.readTree(right)));
        } catch (Exception e) {
            return false;
        }
    }

    private JsonNode canonicalGraph(JsonNode source) {
        JsonNode root = source.deepCopy();
        if (root instanceof ObjectNode object) object.remove("_importDiagnostics");
        JsonNode edges = root.path("workflow").path("graph").path("edges");
        if (edges.isArray()) {
            edges.forEach(edge -> {
                if (!(edge instanceof ObjectNode object)) return;
                if (object.path("sourceHandle").asText("").isBlank()) object.put("sourceHandle", "source");
                if (object.path("targetHandle").asText("").isBlank()) object.put("targetHandle", "target");
            });
        }
        return root;
    }

    @Override
    @Transactional
    public DifyModelMappingEntity upsertModelMapping(long workspaceId, DifyModelMappingRequest request) {
        DifyModelMappingEntity existing = modelMappingMapper.selectOne(
                new LambdaQueryWrapper<DifyModelMappingEntity>()
                        .eq(DifyModelMappingEntity::getWorkspaceId, workspaceId)
                        .eq(DifyModelMappingEntity::getDifyProvider, request.getDifyProvider())
                        .eq(DifyModelMappingEntity::getDifyModel, request.getDifyModel()));

        DifyModelMappingEntity entity = existing == null ? new DifyModelMappingEntity() : existing;
        entity.setWorkspaceId(workspaceId);
        entity.setDifyProvider(request.getDifyProvider());
        entity.setDifyModel(request.getDifyModel());
        entity.setProviderId(request.getProviderId());
        entity.setModelId(request.getModelId());
        entity.setPriority(request.getPriority() == null ? 0 : request.getPriority());

        if (existing == null) {
            modelMappingMapper.insert(entity);
        } else {
            modelMappingMapper.updateById(entity);
        }
        return entity;
    }

    @Override
    public List<DifyModelMappingEntity> listModelMappings(long workspaceId) {
        return modelMappingMapper.selectList(new LambdaQueryWrapper<DifyModelMappingEntity>()
                .eq(DifyModelMappingEntity::getWorkspaceId, workspaceId)
                .orderByAsc(DifyModelMappingEntity::getDifyProvider, DifyModelMappingEntity::getDifyModel));
    }

    // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：正式运行只取发布快照；调试运行取草稿，两者不再共用运行路径；代码来源：AI生成
    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：去掉整体事务，准备阶段与执行落盘各自短事务，避免图执行期间长事务挂库；代码来源：AI生成
    @Override
    public DifyRunExecutionResponse startRun(long workspaceId, long workflowId, DifyWorkflowRunRequest request) {
        return doStartRun(workspaceId, workflowId, request, false);
    }

    @Override
    public DifyRunExecutionResponse startDebugRun(long workspaceId, long workflowId, DifyWorkflowRunRequest request) {
        return doStartRun(workspaceId, workflowId, request, true);
    }

    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：准备逻辑抽为短事务，供同步运行与流式端点共用；代码来源：AI生成
    @Override
    public DifyRunExecutionResponse prepareRun(long workspaceId, long workflowId, DifyWorkflowRunRequest request) {
        return preparedResponse(prepareRunEntity(workspaceId, workflowId, request, false).run());
    }

    @Override
    public DifyRunExecutionResponse prepareDebugRun(long workspaceId, long workflowId, DifyWorkflowRunRequest request) {
        return preparedResponse(prepareRunEntity(workspaceId, workflowId, request, true).run());
    }

    @Override
    public DifyRunExecutionResponse executeStreamRun(long workspaceId, long runId, DifyNodeEventSink sink,
                                                     String username, String baseUrl) {
        DifyWorkflowRunEntity run = requireRun(workspaceId, runId);
        DifyRunContext context = payloadStore.readJson(run.getInputRef(), DifyRunContext.class);
        return execute(run, context, null, sink == null ? DifyNodeEventSink.NOOP : sink, username, baseUrl);
    }

    private DifyRunExecutionResponse preparedResponse(DifyWorkflowRunEntity run) {
        return new DifyRunExecutionResponse(run.getId(), run.getState(), null, null, null, List.of(), 0L);
    }

    private DifyRunExecutionResponse doStartRun(long workspaceId, long workflowId,
                                                DifyWorkflowRunRequest request, boolean debug) {
        PreparedRun prepared = prepareRunEntity(workspaceId, workflowId, request, debug);
        return execute(prepared.run(), prepared.context(), null,
                DifyNodeEventSink.NOOP, currentUsername(), null);
    }

    private PreparedRun prepareRunEntity(long workspaceId, long workflowId,
                                         DifyWorkflowRunRequest request, boolean debug) {
        DifyWorkflowRunRequest payload = request == null ? new DifyWorkflowRunRequest() : request;
        return transactionTemplate().execute(status -> {
            DifyWorkflowEntity workflow = getById(workspaceId, workflowId);
            if (workflow == null) {
                throw new IllegalArgumentException("Dify 工作流不存在: " + workflowId);
            }
            Long revisionId = null;
            String graphJson;
            if (debug) {
                graphJson = workflow.getDraftJson();
            } else {
                revisionId = workflow.getLatestRevisionId();
                if (revisionId == null) {
                    throw new IllegalStateException("Dify 工作流尚未发布，无法正式运行: " + workflowId);
                }
                DifyWorkflowRevisionEntity revision = revisionMapper.selectById(revisionId);
                if (revision == null || revision.getWorkflowId() == null || revision.getWorkflowId() != workflowId) {
                    throw new IllegalStateException("Dify 工作流发布版本不存在: " + revisionId);
                }
                graphJson = revision.getGraphJson();
            }
            if (graphJson == null || graphJson.isBlank()) {
                throw new IllegalStateException("Dify 工作流没有可运行的图: " + workflowId);
            }

            DifyWorkflowRunEntity run = new DifyWorkflowRunEntity();
            run.setWorkflowId(workflowId);
            run.setRevisionId(revisionId);
            run.setRunType(debug ? "DEBUG" : "PUBLISHED");
            // 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：写入运行发起人，供运行记录列表展示；代码来源：AI生成
            run.setCreatedBy(currentUsername());
            run.setWorkspaceId(workspaceId);
            run.setConversationId(payload.getConversationId());
            run.setState("RUNNING");
            run.setMode(workflow.getMode());
            run.setStartedAt(LocalDateTime.now());
            run.setDeleted(0);
            runMapper.insert(run);

            // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：运行图固化进 PayloadStore，后续发布或改草稿不影响已开始的运行；代码来源：AI生成
            DifyRunContext context = new DifyRunContext(graphJson, payload.getInputsJson(), null);
            run.setInputRef(payloadStore.storeJson(workspaceId, context));
            runMapper.updateById(run);
            return new PreparedRun(run, context);
        });
    }

    @Override
    @Transactional
    public DifyRunExecutionResponse abortRun(long workspaceId, long runId) {
        DifyWorkflowRunEntity run = requireRun(workspaceId, runId);
        // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：中止待审批运行时同步取消其暂停行，避免收件箱残留可审批的僵尸待办；代码来源：AI生成
        if (DifyRunStates.WAITING_APPROVAL.equals(run.getState()) && run.getPauseRef() != null) {
            pauseStateMapper.update(new LambdaUpdateWrapper<DifyPauseStateEntity>()
                    .eq(DifyPauseStateEntity::getId, run.getPauseRef())
                    .eq(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_PENDING)
                    .set(DifyPauseStateEntity::getStatus, DifyRunStates.PAUSE_CANCELLED)
                    .set(DifyPauseStateEntity::getResumedAt, LocalDateTime.now()));
            run.setPauseRef(null);
        }
        run.setState("ABORTED");
        run.setCompletedAt(LocalDateTime.now());
        runMapper.updateById(run);
        return toResponse(run, nodeExecutions(runId));
    }

    @Override
    @Transactional
    public DifyRunExecutionResponse retryRunFromFailedNode(long workspaceId, long runId) {
        DifyWorkflowRunEntity run = requireRun(workspaceId, runId);
        DifyRunContext context = payloadStore.readJson(run.getInputRef(), DifyRunContext.class);
        if (context == null || context.failedNodeId() == null || context.failedNodeId().isBlank()) {
            throw new IllegalArgumentException("运行没有可重跑的失败节点: " + runId);
        }
        // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：适配带事件回调的执行方法签名，重跑仍按同步无事件处理；代码来源：AI生成
        return execute(run, context, context.failedNodeId(), DifyNodeEventSink.NOOP, currentUsername(), null);
    }

    @Override
    public DifyRunExecutionResponse getRun(long workspaceId, long runId) {
        return toResponse(requireRun(workspaceId, runId), nodeExecutions(runId));
    }

    // 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：实现运行记录列表查询，按工作区/工作流隔离并按类型过滤；代码来源：AI生成
    // 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：按开始日期范围过滤运行记录，结束日期采用次日零点开区间；代码来源：AI生成
    // 修改人:祝奔；时间：2026-12-14T09:08:39.000Z；修改原因/内容：改用 selectPage 分页并返回总数，page 从 1 开始、size 限 1-100；代码来源：AI生成
    @Override
    public IPage<DifyWorkflowRunSummary> listRuns(long workspaceId, long workflowId, String runType,
                                                  LocalDate startDate, LocalDate endDate, int page, int size) {
        LambdaQueryWrapper<DifyWorkflowRunEntity> query = new LambdaQueryWrapper<DifyWorkflowRunEntity>()
                .eq(DifyWorkflowRunEntity::getWorkspaceId, workspaceId)
                .eq(DifyWorkflowRunEntity::getWorkflowId, workflowId)
                .eq(DifyWorkflowRunEntity::getDeleted, 0)
                .eq(runType != null && !runType.isBlank(), DifyWorkflowRunEntity::getRunType, runType)
                .ge(startDate != null, DifyWorkflowRunEntity::getStartedAt,
                        startDate == null ? null : startDate.atStartOfDay())
                .lt(endDate != null, DifyWorkflowRunEntity::getStartedAt,
                        endDate == null ? null : endDate.plusDays(1).atStartOfDay())
                .orderByDesc(DifyWorkflowRunEntity::getId);
        Page<DifyWorkflowRunEntity> pageable = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        return runMapper.selectPage(pageable, query).convert(this::toRunSummary);
    }

    private DifyWorkflowRunSummary toRunSummary(DifyWorkflowRunEntity run) {
        Long elapsed = null;
        if (run.getStartedAt() != null && run.getCompletedAt() != null) {
            elapsed = Math.max(0, Duration.between(run.getStartedAt(), run.getCompletedAt()).toMillis());
        }
        // 修改人:祝奔；时间：2026-12-15T04:30:00.000Z；修改原因/内容：待审批运行带出审批人，供运行记录展示"待 xxx 审批"；代码来源：AI生成
        String approver = null;
        if (DifyRunStates.WAITING_APPROVAL.equals(run.getState()) && run.getPauseRef() != null) {
            DifyPauseStateEntity pause = pauseStateMapper.selectById(run.getPauseRef());
            if (pause != null) {
                approver = pause.getApprover();
            }
        }
        return new DifyWorkflowRunSummary(
                run.getId(), run.getRunType(), run.getState(), run.getCreatedBy(),
                run.getStartedAt(), run.getCompletedAt(), elapsed, run.getMode(), run.getErrorMessage(),
                approver);
    }

    private DifyWorkflowEntity requireWorkflow(long workspaceId, long id) {
        DifyWorkflowEntity entity = getById(workspaceId, id);
        if (entity == null) {
            throw new IllegalArgumentException("Dify 工作流不存在: " + id);
        }
        return entity;
    }

    private String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("工作流名称不能为空");
        }
        return name.trim();
    }

    private String trimToNull(String text) {
        if (text == null || text.isBlank()) return null;
        return text.trim();
    }

    private String normalizeMode(String mode) {
        return mode == null || mode.isBlank() ? "workflow" : mode.trim();
    }

    private void requireUniqueName(long workspaceId, String name, Long excludeId) {
        DifyWorkflowEntity existing = workflowMapper.selectOne(new LambdaQueryWrapper<DifyWorkflowEntity>()
                .select(DifyWorkflowEntity::getId)
                .eq(DifyWorkflowEntity::getWorkspaceId, workspaceId)
                .eq(DifyWorkflowEntity::getName, name)
                .eq(DifyWorkflowEntity::getDeleted, 0)
                .ne(excludeId != null, DifyWorkflowEntity::getId, excludeId)
                .last("LIMIT 1"));
        if (existing != null) {
            throw new IllegalArgumentException("工作流名称已存在: " + name);
        }
    }

    private String uniqueCopyName(long workspaceId, String sourceName) {
        String base = (sourceName == null || sourceName.isBlank() ? "workflow" : sourceName.trim());
        if (base.length() > 118) base = base.substring(0, 118);
        String candidate = base + " (副本)";
        int suffix = 2;
        while (hasName(workspaceId, candidate)) {
            String tail = " (副本" + suffix + ")";
            candidate = base.substring(0, Math.min(base.length(), 128 - tail.length())) + tail;
            suffix++;
        }
        return candidate;
    }

    private boolean hasName(long workspaceId, String name) {
        return workflowMapper.selectCount(new LambdaQueryWrapper<DifyWorkflowEntity>()
                .eq(DifyWorkflowEntity::getWorkspaceId, workspaceId)
                .eq(DifyWorkflowEntity::getName, name)
                .eq(DifyWorkflowEntity::getDeleted, 0)) > 0;
    }

    /** 优先取 Spring Security 用户名；系统/匿名调用回退为 system。 */
    private String currentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return "system";
        Object principal = auth.getPrincipal();
        if (principal == null || "anonymousUser".equals(principal)) return "system";
        String name = auth.getName();
        return name == null || name.isBlank() ? "system" : name;
    }

    // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：从认证 details 读取用户 ID 写入发布修订；代码来源：AI生成
    /** 发布人 ID；JwtAuthFilter/PAT 认证把用户 ID 放在 Authentication.details。 */
    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return null;
        Object details = auth.getDetails();
        if (details instanceof Number number) return number.longValue();
        return null;
    }

    private DifyWorkflowRunEntity requireRun(long workspaceId, long runId) {
        DifyWorkflowRunEntity run = runMapper.selectOne(new LambdaQueryWrapper<DifyWorkflowRunEntity>()
                .eq(DifyWorkflowRunEntity::getWorkspaceId, workspaceId)
                .eq(DifyWorkflowRunEntity::getId, runId));
        if (run == null) {
            throw new IllegalArgumentException("Dify 运行不存在: " + runId);
        }
        return run;
    }

    private List<DifyNodeExecutionEntity> nodeExecutions(long runId) {
        return nodeExecutionMapper.selectList(new LambdaQueryWrapper<DifyNodeExecutionEntity>()
                .eq(DifyNodeExecutionEntity::getRunId, runId)
                .orderByAsc(DifyNodeExecutionEntity::getId));
    }

    private DifyRunExecutionResponse toResponse(DifyWorkflowRunEntity run,
                                                 List<DifyNodeExecutionEntity> executions) {
        String output = null;
        if (run.getOutputRef() != null && !run.getOutputRef().isBlank()) {
            output = payloadStore.readString(run.getOutputRef());
        }
        return new DifyRunExecutionResponse(run.getId(), run.getState(), run.getErrorMessage(),
                null, output, executions, elapsedMs(run, executions));
    }

    // 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：按起止时间计算运行总耗时，缺失时退化为节点耗时求和；代码来源：AI生成
    private Long elapsedMs(DifyWorkflowRunEntity run, List<DifyNodeExecutionEntity> executions) {
        if (run.getStartedAt() != null && run.getCompletedAt() != null) {
            long ms = Duration.between(run.getStartedAt(), run.getCompletedAt()).toMillis();
            if (ms >= 0) return ms;
        }
        long sum = 0;
        for (DifyNodeExecutionEntity execution : executions) {
            sum += execution.getElapsedMs() == null ? 0 : execution.getElapsedMs();
        }
        return sum;
    }

    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：图执行保持在事务外，节点轨迹与终态改为短事务落盘，并向图引擎透传事件回调；代码来源：AI生成
    private DifyRunExecutionResponse execute(DifyWorkflowRunEntity run, DifyRunContext context,
                                             String startNodeId, DifyNodeEventSink sink,
                                             String username, String baseUrl) {
        try {
            JsonNode root = objectMapper.readTree(context.graphJson());
            JsonNode graph = root.path("workflow").path("graph");
            DifyGraphConfig config = DifyGraphConfig.defaults();
            DifyNodeRegistry registry = DifyNodeRegistries.withIteration(
                    DifyNodeRegistries.full(llmPort, modelMappingPort, httpPort, codeExecutorPort, agentPort, knowledgeRetrievalPort, mcpPort),
                    graph, config);

            Map<String, Object> systemInputs = new LinkedHashMap<>();
            if (context.inputsJson() != null && !context.inputsJson().isBlank()) {
                JsonNode inputs = objectMapper.readTree(context.inputsJson());
                if (inputs.isObject()) {
                    inputs.fields().forEachRemaining(entry -> systemInputs.put(entry.getKey(), entry.getValue()));
                }
            }
            DifyVariablePool pool = DifyVariablePool.fromGraph(root, systemInputs, objectMapper);

            DifyRunResult result = new DifyGraphEngine(graph, registry, pool, objectMapper, config,
                    run.getId(), run.getConversationId(), run.getWorkspaceId(), startNodeId,
                    sink, username, baseUrl).run();

            transactionTemplate().executeWithoutResult(status -> {
                for (DifyNodeExecutionRecord record : result.nodeExecutions()) {
                    DifyNodeExecutionEntity entity = new DifyNodeExecutionEntity();
                    entity.setRunId(run.getId());
                    entity.setNodeId(record.nodeId());
                    entity.setNodeType(record.nodeType());
                    entity.setStatus(record.status());
                    // 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：持久化节点入参快照，供调试详情查看；代码来源：AI生成
                    entity.setInputJson(record.inputs() == null ? null : record.inputs().toString());
                    entity.setOutputJson(record.outputs() == null ? null : record.outputs().toString());
                    entity.setErrorMessage(record.errorMessage());
                    entity.setElapsedMs(record.elapsedMs());
                    entity.setIterationIndex(record.iterationIndex());
                    nodeExecutionMapper.insert(entity);
                }

                DifyRunContext updated = new DifyRunContext(
                        context.graphJson(), context.inputsJson(), result.failedNodeId());
                run.setInputRef(payloadStore.storeJson(run.getWorkspaceId(), updated));
                // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：暂停运行落 WAITING_APPROVAL、不写终态时间，并持久化断点与待审产物；代码来源：AI生成
                if (result.paused()) {
                    persistPause(run, result);
                } else {
                    // 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：协作式停止的流式运行落为 ABORTED，避免被 FAILED 覆盖；代码来源：AI生成
                    run.setState(sink.isStopRequested() ? "ABORTED"
                            : result.succeeded() ? "COMPLETED" : "FAILED");
                    run.setErrorMessage(result.errorMessage());
                    run.setOutputRef(payloadStore.storeJson(run.getWorkspaceId(), result.outputs()));
                    run.setCompletedAt(LocalDateTime.now());
                }
                runMapper.updateById(run);

                writeConversationVariables(run, pool);
            });
            List<DifyNodeExecutionEntity> executions = nodeExecutions(run.getId());
            // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：暂停运行无最终输出，避免读取空 outputRef；代码来源：AI生成
            String outputJson = run.getOutputRef() == null ? null : payloadStore.readString(run.getOutputRef());
            return new DifyRunExecutionResponse(run.getId(), run.getState(), run.getErrorMessage(),
                    result.failedNodeId(), outputJson,
                    executions, elapsedMs(run, executions));
        } catch (Exception e) {
            transactionTemplate().executeWithoutResult(status -> {
                run.setState(sink.isStopRequested() ? "ABORTED" : "FAILED");
                run.setErrorMessage(e.getMessage());
                run.setCompletedAt(LocalDateTime.now());
                runMapper.updateById(run);
            });
            List<DifyNodeExecutionEntity> executions = nodeExecutions(run.getId());
            return new DifyRunExecutionResponse(run.getId(), run.getState(), run.getErrorMessage(),
                    startNodeId, null, executions, elapsedMs(run, executions));
        }
    }

    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：持久化人工审批暂停行，产物与引擎快照走 PayloadStore，运行记录关联 pauseRef；代码来源：AI生成
    private void persistPause(DifyWorkflowRunEntity run, DifyRunResult result) {
        DifyPauseRequest request = result.pauseRequest();
        if (request == null || result.engineSnapshot() == null) {
            throw new IllegalStateException("人工审批暂停缺少元数据或断点快照");
        }
        DifyPauseStateEntity pause = new DifyPauseStateEntity();
        pause.setRunId(run.getId());
        pause.setWorkflowId(run.getWorkflowId());
        pause.setWorkspaceId(run.getWorkspaceId());
        pause.setNodeId(result.engineSnapshot().pausedNodeId());
        pause.setNodeTitle(request.nodeTitle());
        pause.setPauseToken(request.pauseToken());
        pause.setApprover(request.approver());
        pause.setStatus(DifyRunStates.PAUSE_PENDING);
        pause.setProductRef(payloadStore.storeJson(run.getWorkspaceId(), request.material()));
        pause.setEngineStateRef(payloadStore.storeJson(run.getWorkspaceId(), result.engineSnapshot()));
        pause.setStateJson(request.nodeTitle());
        pause.setPausedAt(LocalDateTime.now());
        if (request.timeoutSecs() != null && request.timeoutSecs() > 0) {
            pause.setResumeDeadline(pause.getPausedAt().plusSeconds(request.timeoutSecs()));
        }
        pauseStateMapper.insert(pause);

        run.setState(DifyRunStates.WAITING_APPROVAL);
        run.setErrorMessage(null);
        run.setPauseRef(pause.getId());
    }

    /** advanced-chat 会话变量跨 run 写回；按 (workspace, workflow, conversation, name)  upsert。 */
    private void writeConversationVariables(DifyWorkflowRunEntity run, DifyVariablePool pool) {
        if (run.getConversationId() == null || run.getConversationId().isBlank()) {
            return;
        }
        pool.getByPrefix(DifyVariablePool.CONVERSATION).forEach((name, value) -> {
            DifyConversationStateEntity existing = conversationStateMapper.selectOne(
                    new LambdaQueryWrapper<DifyConversationStateEntity>()
                            .eq(DifyConversationStateEntity::getWorkspaceId, run.getWorkspaceId())
                            .eq(DifyConversationStateEntity::getWorkflowId, run.getWorkflowId())
                            .eq(DifyConversationStateEntity::getConversationId, run.getConversationId())
                            .eq(DifyConversationStateEntity::getVariableName, name));
            DifyConversationStateEntity entity = existing == null ? new DifyConversationStateEntity() : existing;
            entity.setWorkspaceId(run.getWorkspaceId());
            entity.setWorkflowId(run.getWorkflowId());
            entity.setConversationId(run.getConversationId());
            entity.setVariableName(name);
            entity.setValueJson(value == null ? null : value.toString());
            if (existing == null) {
                conversationStateMapper.insert(entity);
            } else {
                conversationStateMapper.updateById(entity);
            }
        });
    }
}
