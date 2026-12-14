package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：新增发布隔离测试，验证正式运行取发布快照、调试运行取草稿；代码来源：AI生成

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import vip.mate.MateClawApplication;
import vip.mate.workflow.dify.api.dto.DifyPublishResult;
import vip.mate.workflow.dify.api.dto.DifyPublishedWorkflow;
import vip.mate.workflow.dify.api.dto.DifyRunExecutionResponse;
import vip.mate.workflow.dify.api.dto.DifyWorkflowDraftRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowImportRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunRequest;
import vip.mate.workflow.dify.model.DifyRunContext;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.repository.DifyWorkflowMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRunMapper;
import vip.mate.workflow.dify.service.DifyWorkflowService;
import vip.mate.workflow.runtime.PayloadStore;

import static org.junit.jupiter.api.Assertions.*;

/** 验证草稿与发布版本隔离：发布后改草稿不影响正式运行，调试运行仍使用最新草稿。 */
@SpringBootTest(
        classes = MateClawApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:dify_publish_${random.uuid};MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "spring.ai.dashscope.api-key=test-key",
        "spring.main.web-application-type=none"
})
class DifyPublishIsolationTest {

    @Autowired private DifyWorkflowService workflowService;
    @Autowired private DifyWorkflowMapper workflowMapper;
    @Autowired private DifyWorkflowRunMapper runMapper;
    @Autowired private PayloadStore payloadStore;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void publishedRunUsesImmutableSnapshotWhileDebugRunUsesDraft() throws Exception {
        long workspaceId = 601L;
        long workflowId = createWorkflow(workspaceId);
        DifyWorkflowEntity beforePublish = workflowMapper.selectById(workflowId);
        assertTrue(beforePublish.getDraftJson().contains("_importDiagnostics"));

        DifyPublishResult published = workflowService.publish(workspaceId, workflowId, "first release");
        assertEquals(1, published.revision());
        DifyWorkflowEntity afterPublish = workflowMapper.selectById(workflowId);
        assertNotNull(afterPublish.getLatestRevisionId());
        assertEquals("PUBLISHED", afterPublish.getStatus());
        assertEquals(0, afterPublish.getDirty());
        assertNotNull(afterPublish.getPublishTime());

        DifyPublishedWorkflow snapshot = workflowService.getPublished(workspaceId, workflowId);
        assertNotNull(snapshot);
        assertEquals(1, snapshot.revision());
        assertFalse(snapshot.graphJson().contains("_importDiagnostics"));
        String publishedGraph = snapshot.graphJson();

        // 发布后修改草稿：加一个标记字段，模拟未发布的画布改动。
        DifyWorkflowDraftRequest draftRequest = new DifyWorkflowDraftRequest();
        ObjectNode changed = (ObjectNode) objectMapper.readTree(beforePublish.getDraftJson());
        changed.put("_draftMarker", "changed");
        draftRequest.setGraphJson(changed.toString());
        workflowService.saveDraft(workspaceId, workflowId, draftRequest);
        assertEquals(1, workflowMapper.selectById(workflowId).getDirty());

        DifyWorkflowRunRequest request = new DifyWorkflowRunRequest();
        request.setInputsJson("{\"query\":\"hello\"}");

        DifyRunExecutionResponse publishedRun = workflowService.startRun(workspaceId, workflowId, request);
        assertEquals("COMPLETED", publishedRun.state(), publishedRun.errorMessage());
        var publishedRunRow = runMapper.selectById(publishedRun.runId());
        assertEquals("PUBLISHED", publishedRunRow.getRunType());
        assertEquals(afterPublish.getLatestRevisionId(), publishedRunRow.getRevisionId());
        String publishedRunGraph = payloadStore.readJson(publishedRunRow.getInputRef(), DifyRunContext.class).graphJson();
        assertEquals(publishedGraph, publishedRunGraph);
        assertFalse(publishedRunGraph.contains("_draftMarker"));

        DifyRunExecutionResponse debugRun = workflowService.startDebugRun(workspaceId, workflowId, request);
        assertEquals("COMPLETED", debugRun.state(), debugRun.errorMessage());
        var debugRunRow = runMapper.selectById(debugRun.runId());
        assertEquals("DEBUG", debugRunRow.getRunType());
        assertNull(debugRunRow.getRevisionId());
        String debugRunGraph = payloadStore.readJson(debugRunRow.getInputRef(), DifyRunContext.class).graphJson();
        assertTrue(debugRunGraph.contains("_draftMarker"));
    }

    // 修改人:祝奔；时间：2026-12-14T06:24:39.104Z；修改原因/内容：验证相同内容保存不误报未发布、真实修改置脏、改回线上清除脏标记；代码来源：AI生成
    @Test
    void saveDraftMarksDirtyOnlyWhenGraphContentChanges() throws Exception {
        long workspaceId = 603L;
        long workflowId = createWorkflow(workspaceId);
        String originalDraft = workflowMapper.selectById(workflowId).getDraftJson();
        workflowService.publish(workspaceId, workflowId, null);
        assertEquals(0, workflowMapper.selectById(workflowId).getDirty());

        DifyWorkflowDraftRequest same = new DifyWorkflowDraftRequest();
        ObjectNode sameGraph = (ObjectNode) objectMapper.readTree(originalDraft);
        sameGraph.set("_importDiagnostics", objectMapper.createArrayNode());
        same.setGraphJson(sameGraph.toString());
        workflowService.saveDraft(workspaceId, workflowId, same);
        assertEquals(0, workflowMapper.selectById(workflowId).getDirty());

        DifyWorkflowDraftRequest changed = new DifyWorkflowDraftRequest();
        ObjectNode changedGraph = (ObjectNode) objectMapper.readTree(originalDraft);
        ObjectNode firstNode = (ObjectNode) changedGraph.path("workflow").path("graph").path("nodes").get(0);
        ((ObjectNode) firstNode.path("data")).put("title", "Changed");
        changed.setGraphJson(changedGraph.toString());
        workflowService.saveDraft(workspaceId, workflowId, changed);
        assertEquals(1, workflowMapper.selectById(workflowId).getDirty());

        DifyWorkflowDraftRequest reverted = new DifyWorkflowDraftRequest();
        reverted.setGraphJson(originalDraft);
        workflowService.saveDraft(workspaceId, workflowId, reverted);
        assertEquals(0, workflowMapper.selectById(workflowId).getDirty());
    }

    @Test
    void publishedRunRejectedWhenWorkflowNeverPublished() {
        long workspaceId = 602L;
        long workflowId = createWorkflow(workspaceId);
        assertNull(workflowService.getPublished(workspaceId, workflowId));
        assertThrows(IllegalStateException.class,
                () -> workflowService.startRun(workspaceId, workflowId, new DifyWorkflowRunRequest()));
    }

    private long createWorkflow(long workspaceId) {
        DifyWorkflowImportRequest request = new DifyWorkflowImportRequest();
        request.setName("publish-isolation");
        request.setYaml("""
                version: 0.3.1
                kind: app
                app:
                  name: publish-isolation
                  mode: workflow
                workflow:
                  conversation_variables: []
                  environment_variables: []
                  features: {}
                  graph:
                    nodes:
                      - id: start-1
                        data: {type: start, title: Start}
                      - id: end-1
                        data: {type: end, title: End,
                               outputs: [{variable: result, value_selector: [start-1, query], value_type: string}]}
                    edges:
                      - {id: e1, source: start-1, target: end-1, sourceHandle: source, targetHandle: target}
                """);
        return workflowService.importDraft(workspaceId, request).getId();
    }
}
