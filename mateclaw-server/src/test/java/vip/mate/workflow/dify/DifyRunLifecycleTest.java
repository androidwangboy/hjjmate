package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-09T04:31:37.348Z；修改原因/内容：第11步增加运行持久化、中止、失败点重跑与会话变量写回测试；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T04:31:53.958Z；修改原因/内容：会话变量以 JSON 文本存储，断言改为包含匹配；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：运行生命周期测试改走调试运行端点，正式运行仅使用发布快照；代码来源：AI生成

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import vip.mate.MateClawApplication;
import vip.mate.workflow.dify.api.dto.DifyRunExecutionResponse;
import vip.mate.workflow.dify.api.dto.DifyWorkflowImportRequest;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunRequest;
import vip.mate.workflow.dify.model.DifyConversationStateEntity;
import vip.mate.workflow.dify.model.DifyRunContext;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.repository.DifyConversationStateMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRunMapper;
import vip.mate.workflow.dify.service.DifyWorkflowService;
import vip.mate.workflow.runtime.PayloadStore;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 第 11 步交付物验证：运行轨迹落库、中止、从失败节点重跑、会话变量跨 run 持久化。 */
@SpringBootTest(
        classes = MateClawApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:dify_run_${random.uuid};MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "spring.ai.dashscope.api-key=test-key",
        "spring.main.web-application-type=none"
})
class DifyRunLifecycleTest {

    @Autowired private DifyWorkflowService workflowService;
    @Autowired private DifyWorkflowRunMapper runMapper;
    @Autowired private DifyConversationStateMapper conversationStateMapper;
    @Autowired private PayloadStore payloadStore;

    @Test
    void runPersistsTraceOutputsAndConversationVariables() {
        long workspaceId = 501L;
        long workflowId = createWorkflow(workspaceId);

        DifyWorkflowRunRequest request = new DifyWorkflowRunRequest();
        request.setInputsJson("{\"query\":\"hello\"}");
        request.setConversationId("conv-run-1");
        DifyRunExecutionResponse result = workflowService.startDebugRun(workspaceId, workflowId, request);

        assertEquals("COMPLETED", result.state(), result.errorMessage());
        assertNotNull(result.runId());
        assertTrue(result.outputJson().contains("hello"));
        assertEquals(2, result.nodeExecutions().size());
        // 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：断言节点入参快照与运行总耗时随调试结果返回；代码来源：AI生成
        var startExecution = result.nodeExecutions().get(0);
        assertNotNull(startExecution.getInputJson());
        assertTrue(startExecution.getInputJson().contains("sys"));
        assertNotNull(result.elapsedMs());
        assertTrue(result.elapsedMs() >= 0);
        assertEquals("COMPLETED", runMapper.selectById(result.runId()).getState());

        List<DifyConversationStateEntity> states = conversationStateMapper.selectList(
                new LambdaQueryWrapper<DifyConversationStateEntity>()
                        .eq(DifyConversationStateEntity::getWorkspaceId, workspaceId)
                        .eq(DifyConversationStateEntity::getConversationId, "conv-run-1"));
        assertEquals(1, states.size());
        assertTrue(states.get(0).getValueJson().contains("dify"));
    }

    @Test
    void abortRunMarksState() {
        long workspaceId = 502L;
        long workflowId = createWorkflow(workspaceId);
        DifyWorkflowRunRequest request = new DifyWorkflowRunRequest();
        request.setInputsJson("{\"query\":\"x\"}");
        DifyRunExecutionResponse run = workflowService.startDebugRun(workspaceId, workflowId, request);

        DifyRunExecutionResponse aborted = workflowService.abortRun(workspaceId, run.runId());
        assertEquals("ABORTED", aborted.state());
        assertEquals("ABORTED", runMapper.selectById(run.runId()).getState());
    }

    @Test
    void retryFromFailedNodeReexecutesAndCompletes() {
        long workspaceId = 503L;
        long workflowId = createWorkflow(workspaceId);
        DifyWorkflowRunRequest request = new DifyWorkflowRunRequest();
        request.setInputsJson("{\"query\":\"retry\"}");
        DifyRunExecutionResponse first = workflowService.startDebugRun(workspaceId, workflowId, request);
        assertEquals("COMPLETED", first.state());

        var entity = runMapper.selectById(first.runId());
        DifyRunContext context = payloadStore.readJson(entity.getInputRef(), DifyRunContext.class);
        DifyRunContext withFailure = new DifyRunContext(context.graphJson(), context.inputsJson(), "start-1");
        entity.setInputRef(payloadStore.storeJson(workspaceId, withFailure));
        entity.setState("FAILED");
        runMapper.updateById(entity);

        DifyRunExecutionResponse retried = workflowService.retryRunFromFailedNode(workspaceId, first.runId());
        assertEquals("COMPLETED", retried.state(), retried.errorMessage());
        assertTrue(retried.outputJson().contains("retry"));
        assertTrue(retried.nodeExecutions().size() >= 2);
    }

    private long createWorkflow(long workspaceId) {
        DifyWorkflowImportRequest request = new DifyWorkflowImportRequest();
        request.setName("run-lifecycle");
        request.setYaml("""
                version: 0.3.1
                kind: app
                app:
                  name: run-lifecycle
                  mode: advanced-chat
                workflow:
                  conversation_variables:
                    - {name: topic, value: dify, value_type: string}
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
        DifyWorkflowEntity created = workflowService.importDraft(workspaceId, request);
        return created.getId();
    }
}
