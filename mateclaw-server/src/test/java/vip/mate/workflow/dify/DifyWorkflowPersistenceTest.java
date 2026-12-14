package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-09T02:00:29.176Z；修改原因/内容：第2步增加 V202 七张表的持久化集成测试；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T06:10:54.243Z；修改原因/内容：覆盖创建、复制、软删除与名称复用；代码来源：AI生成

// 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：运行记录列表测试所需的摘要类型与时间类型；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T09:08:39.000Z；修改原因/内容：运行记录分页测试所需的 IPage 类型；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T09:12:48.000Z；修改原因/内容：修正 IPage 导入路径为 core.metadata；代码来源：AI生成
import com.baomidou.mybatisplus.core.metadata.IPage;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunSummary;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import vip.mate.MateClawApplication;
import vip.mate.workflow.dify.api.dto.DifyModelMappingRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowDraftRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowCreateRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowMetaRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowImportRequest;
import vip.mate.workflow.dify.model.DifyConversationStateEntity;
import vip.mate.workflow.dify.model.DifyNodeExecutionEntity;
import vip.mate.workflow.dify.model.DifyPauseStateEntity;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.model.DifyWorkflowRevisionEntity;
import vip.mate.workflow.dify.model.DifyWorkflowRunEntity;
import vip.mate.workflow.dify.repository.DifyConversationStateMapper;
import vip.mate.workflow.dify.repository.DifyNodeExecutionMapper;
import vip.mate.workflow.dify.repository.DifyPauseStateMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRevisionMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRunMapper;
import vip.mate.workflow.dify.service.DifyWorkflowService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** 验证 V202 建立的 7 张 mate_dify_* 表均可读写，且工作流服务持久化路径可用。 */
@SpringBootTest(
        classes = MateClawApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:dify_persist_${random.uuid};MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "spring.ai.dashscope.api-key=test-key",
        "spring.main.web-application-type=none"
})
class DifyWorkflowPersistenceTest {

    @Autowired private DifyWorkflowService workflowService;
    @Autowired private DifyWorkflowRevisionMapper revisionMapper;
    @Autowired private DifyWorkflowRunMapper runMapper;
    @Autowired private DifyNodeExecutionMapper nodeExecutionMapper;
    @Autowired private DifyConversationStateMapper conversationStateMapper;
    @Autowired private DifyPauseStateMapper pauseStateMapper;

    @Test
    void importDraftAndSaveDraftRoundTrip() {
        long workspaceId = 42L;
        DifyWorkflowImportRequest importRequest = new DifyWorkflowImportRequest();
        importRequest.setYaml("version: 0.3.1\nkind: app\n");
        importRequest.setName("echo");

        DifyWorkflowEntity created = workflowService.importDraft(workspaceId, importRequest);
        assertNotNull(created.getId());
        assertEquals("echo", created.getName());
        assertEquals("workflow", created.getMode());

        DifyWorkflowDraftRequest draftRequest = new DifyWorkflowDraftRequest();
        draftRequest.setGraphJson("{\"nodes\":[],\"edges\":[]}");
        draftRequest.setImportedDslVersion("0.3.1");
        DifyWorkflowEntity saved = workflowService.saveDraft(workspaceId, created.getId(), draftRequest);

        assertEquals("{\"nodes\":[],\"edges\":[]}", saved.getDraftJson());
        assertEquals("0.3.1", saved.getImportedDslVersion());
        assertEquals(1, workflowService.listByWorkspace(workspaceId).size());
    }

    @Test
    void createCopyAndDeleteWorkflow() {
        long workspaceId = 45L;
        DifyWorkflowCreateRequest request = new DifyWorkflowCreateRequest();
        request.setName("blank");
        request.setDescription("卡片描述");

        DifyWorkflowEntity created = workflowService.create(workspaceId, request);
        assertNotNull(created.getId());
        assertEquals("{}", created.getDraftJson());

        DifyWorkflowEntity copied = workflowService.copy(workspaceId, created.getId(),
                new DifyWorkflowMetaRequest());
        assertEquals("blank (副本)", copied.getName());
        assertEquals(2, workflowService.listByWorkspace(workspaceId).size());

        workflowService.delete(workspaceId, copied.getId());
        assertEquals(1, workflowService.listByWorkspace(workspaceId).size());

        DifyWorkflowCreateRequest again = new DifyWorkflowCreateRequest();
        again.setName("blank (副本)");
        assertEquals("blank (副本)", workflowService.create(workspaceId, again).getName());
    }

    @Test
    void modelMappingCanBeUpserted() {
        long workspaceId = 43L;
        DifyModelMappingRequest request = new DifyModelMappingRequest();
        request.setDifyProvider("openai");
        request.setDifyModel("gpt-3.5-turbo");
        request.setProviderId("openai");
        request.setModelId(1001L);

        workflowService.upsertModelMapping(workspaceId, request);
        request.setModelId(1002L);
        request.setPriority(5);
        workflowService.upsertModelMapping(workspaceId, request);

        assertEquals(1, workflowService.listModelMappings(workspaceId).size());
        assertEquals(1002L, workflowService.listModelMappings(workspaceId).get(0).getModelId());
    }

    // 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：验证运行记录按类型过滤、调用人与耗时映射；代码来源：AI生成
    @Test
    void listRunsFiltersByTypeAndExposesCaller() {
        long workspaceId = 46L;
        DifyWorkflowCreateRequest createRequest = new DifyWorkflowCreateRequest();
        createRequest.setName("run-history");
        DifyWorkflowEntity workflow = workflowService.create(workspaceId, createRequest);

        LocalDateTime start = LocalDateTime.of(2026, 12, 14, 8, 0, 0);
        DifyWorkflowRunEntity debug = new DifyWorkflowRunEntity();
        debug.setWorkflowId(workflow.getId());
        debug.setWorkspaceId(workspaceId);
        debug.setRunType("DEBUG");
        debug.setCreatedBy("alice");
        debug.setState("COMPLETED");
        debug.setStartedAt(start);
        debug.setCompletedAt(start.plusSeconds(3));
        debug.setDeleted(0);
        runMapper.insert(debug);

        DifyWorkflowRunEntity published = new DifyWorkflowRunEntity();
        published.setWorkflowId(workflow.getId());
        published.setWorkspaceId(workspaceId);
        published.setRunType("PUBLISHED");
        published.setCreatedBy("bob");
        published.setState("FAILED");
        published.setStartedAt(start);
        published.setCompletedAt(start.plusSeconds(7));
        published.setDeleted(0);
        runMapper.insert(published);

        // 修改人:祝奔；时间：2026-12-14T09:08:39.000Z；修改原因/内容：适配分页查询并验证总数与每页条数；代码来源：AI生成
        IPage<DifyWorkflowRunSummary> all = workflowService.listRuns(workspaceId, workflow.getId(), null, null, null, 1, 15);
        assertEquals(2, all.getTotal());
        assertEquals(2, all.getRecords().size());
        assertEquals(1, workflowService.listRuns(workspaceId, workflow.getId(), "DEBUG", null, null, 1, 15).getTotal());
        assertEquals(1, workflowService.listRuns(workspaceId, workflow.getId(), "PUBLISHED", null, null, 1, 15).getTotal());

        IPage<DifyWorkflowRunSummary> firstPage = workflowService.listRuns(workspaceId, workflow.getId(), null, null, null, 1, 1);
        assertEquals(2, firstPage.getTotal());
        assertEquals(1, firstPage.getRecords().size());
        assertEquals(2, firstPage.getPages());

        DifyWorkflowRunSummary newest = all.getRecords().get(0);
        assertEquals("bob", newest.createdBy());
        assertEquals("PUBLISHED", newest.runType());
        assertEquals(7000L, newest.elapsedMs());
        assertEquals(3000L, workflowService.listRuns(workspaceId, workflow.getId(), "DEBUG", null, null, 1, 15).getRecords().get(0).elapsedMs());
    }

    @Test
    void remainingFiveTablesAreUsable() {
        DifyWorkflowRevisionEntity revision = new DifyWorkflowRevisionEntity();
        revision.setWorkflowId(1L);
        revision.setRevision(1);
        revision.setGraphJson("{}");
        revision.setDslVersion("0.6.0");
        revisionMapper.insert(revision);

        DifyWorkflowRunEntity run = new DifyWorkflowRunEntity();
        run.setWorkflowId(1L);
        run.setRevisionId(revision.getId());
        run.setWorkspaceId(44L);
        run.setState("running");
        run.setMode("workflow");
        runMapper.insert(run);

        DifyNodeExecutionEntity node = new DifyNodeExecutionEntity();
        node.setRunId(run.getId());
        node.setNodeId("node-1");
        node.setNodeType("start");
        node.setStatus("succeeded");
        nodeExecutionMapper.insert(node);

        DifyConversationStateEntity state = new DifyConversationStateEntity();
        state.setWorkspaceId(44L);
        state.setWorkflowId(1L);
        state.setConversationId("conv-1");
        state.setVariableName("name");
        state.setValueJson("\"alice\"");
        conversationStateMapper.insert(state);

        DifyPauseStateEntity pause = new DifyPauseStateEntity();
        pause.setRunId(run.getId());
        pause.setNodeId("node-1");
        pause.setStateJson("{}");
        pauseStateMapper.insert(pause);

        assertEquals(1, revisionMapper.selectById(revision.getId()) != null ? 1 : 0);
        assertEquals(1, runMapper.selectById(run.getId()) != null ? 1 : 0);
        assertEquals(1, nodeExecutionMapper.selectById(node.getId()) != null ? 1 : 0);
        assertEquals(1, conversationStateMapper.selectById(state.getId()) != null ? 1 : 0);
        assertEquals(1, pauseStateMapper.selectById(pause.getId()) != null ? 1 : 0);
    }
}
