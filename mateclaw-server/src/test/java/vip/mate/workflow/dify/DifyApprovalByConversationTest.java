package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-25T08:00:41.297Z；修改原因/内容：新增单测：按会话查 Dify 待审批的匹配与权限过滤；代码来源：AI生成

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vip.mate.workflow.dify.model.DifyPauseStateEntity;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.model.DifyWorkflowRunEntity;
import vip.mate.workflow.dify.repository.DifyNodeExecutionMapper;
import vip.mate.workflow.dify.repository.DifyPauseStateMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRunMapper;
import vip.mate.workflow.dify.runtime.DifyRunStates;
import vip.mate.workflow.dify.service.DifyApprovalService;
import vip.mate.workflow.dify.service.DifyModelMappingPort;
import vip.mate.workflow.dify.service.DifyWorkflowService;
import vip.mate.workflow.runtime.PayloadStore;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 按会话查 Dify 待审批：pendingId 前缀、会话匹配、审批人过滤、状态过滤。 */
class DifyApprovalByConversationTest {

    private static final long WS = 1L;
    private static final long PAUSE_ID = 2136355722923380738L;
    private static final long RUN_ID = 900L;
    private static final long WF_ID = 301L;
    private static final String CONV = "conv-abc";

    private DifyPauseStateMapper pauseMapper;
    private DifyWorkflowRunMapper runMapper;
    private DifyWorkflowMapper workflowMapper;
    private DifyApprovalService service;

    @BeforeEach
    void setUp() {
        pauseMapper = mock(DifyPauseStateMapper.class);
        runMapper = mock(DifyWorkflowRunMapper.class);
        workflowMapper = mock(DifyWorkflowMapper.class);
        service = new DifyApprovalService(
                pauseMapper, runMapper, workflowMapper,
                mock(DifyNodeExecutionMapper.class),
                mock(PayloadStore.class), new ObjectMapper(),
                null, null,
                mock(vip.mate.workflow.dify.runtime.DifyLlmPort.class),
                mock(vip.mate.workflow.dify.runtime.DifyHttpPort.class),
                mock(vip.mate.workflow.dify.runtime.DifyCodeExecutorPort.class),
                mock(DifyModelMappingPort.class),
                mock(vip.mate.workflow.dify.runtime.DifyAgentPort.class),
                mock(vip.mate.workflow.dify.runtime.DifyKnowledgeRetrievalPort.class),
                mock(vip.mate.workflow.dify.runtime.DifyMcpPort.class));

        DifyWorkflowRunEntity run = new DifyWorkflowRunEntity();
        run.setId(RUN_ID);
        run.setWorkflowId(WF_ID);
        run.setConversationId(CONV);
        when(runMapper.selectById(RUN_ID)).thenReturn(run);

        DifyWorkflowEntity wf = new DifyWorkflowEntity();
        wf.setId(WF_ID);
        wf.setName("示例工作流");
        when(workflowMapper.selectById(WF_ID)).thenReturn(wf);
    }

    @Test
    void returnsDifyPendingWithPrefixForMatchingConversation() {
        when(pauseMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(pause(PAUSE_ID, RUN_ID, DifyRunStates.PAUSE_PENDING, "")));

        List<Map<String, Object>> result = service.listPendingByConversation(WS, "alice", CONV);
        assertEquals(1, result.size());
        assertEquals("dify:" + PAUSE_ID, result.get(0).get("pendingId"));
        assertEquals("pending", result.get(0).get("status"));
        assertEquals("示例工作流", result.get(0).get("toolName"));
    }

    @Test
    void excludesOtherConversationAndNonPendingAndWrongApprover() {
        when(pauseMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(
                pause(PAUSE_ID, RUN_ID, DifyRunStates.PAUSE_PENDING, "bob"),        // 审批人不匹配
                pause(PAUSE_ID + 1, RUN_ID, DifyRunStates.PAUSE_APPROVED, ""),      // 已结算
                pause(PAUSE_ID + 2, RUN_ID + 2, DifyRunStates.PAUSE_PENDING, ""))); // run 指向其它会话
        when(runMapper.selectById(RUN_ID + 2)).thenReturn(otherConvRun());

        List<Map<String, Object>> result = service.listPendingByConversation(WS, "alice", CONV);
        assertTrue(result.isEmpty(), "不应返回任何待审批: " + result);
    }

    private static DifyPauseStateEntity pause(long id, long runId, String status, String approver) {
        DifyPauseStateEntity p = new DifyPauseStateEntity();
        p.setId(id);
        p.setRunId(runId);
        p.setWorkspaceId(WS);
        p.setStatus(status);
        p.setApprover(approver);
        return p;
    }

    private static DifyWorkflowRunEntity otherConvRun() {
        DifyWorkflowRunEntity run = new DifyWorkflowRunEntity();
        run.setId(RUN_ID);
        run.setWorkflowId(WF_ID);
        run.setConversationId("other-conv");
        return run;
    }
}
