package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-25T01:45:09.264Z；修改原因/内容：新增绑定工作流工具回调的单元测试；代码来源：AI生成

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import vip.mate.agent.context.ChatOrigin;
import vip.mate.channel.web.ChatStreamTracker;
import vip.mate.workflow.dify.api.dto.DifyRunExecutionResponse;
import vip.mate.workflow.dify.api.dto.DifyWorkflowRunRequest;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.repository.DifyWorkflowMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRevisionMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRunMapper;
import vip.mate.workflow.dify.service.BoundDifyWorkflowTool;
import vip.mate.workflow.dify.service.DifyWorkflowService;
import vip.mate.workflow.dify.stream.DifyNodeEventSink;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 绑定工作流工具：工具定义、输入规范化、prepareRun+executeStreamRun 调用与深度限制。 */
class BoundDifyWorkflowToolTest {

    private static final long WORKFLOW_ID = 301L;

    @Test
    void toolDefinitionHasFixedNameAndStartVariablesInDescription() {
        DifyWorkflowService service = mock(DifyWorkflowService.class);
        DifyWorkflowMapper wfMapper = mock(DifyWorkflowMapper.class);
        DifyWorkflowRevisionMapper revMapper = mock(DifyWorkflowRevisionMapper.class);
        DifyWorkflowRunMapper runMapper = mock(DifyWorkflowRunMapper.class);
        ChatStreamTracker tracker = mock(ChatStreamTracker.class);
        BoundDifyWorkflowTool tool = new BoundDifyWorkflowTool(
                service, wfMapper, revMapper, runMapper, tracker, new ObjectMapper());

        DifyWorkflowEntity wf = new DifyWorkflowEntity();
        wf.setId(WORKFLOW_ID);
        wf.setName("示例工作流");
        wf.setDescription("演示");
        wf.setDraftJson("""
                {"workflow":{"graph":{"nodes":[
                  {"id":"s","data":{"type":"start","variables":[{"variable":"sys.query","label":"问题"}]}}
                ],"edges":[]}}}
                """);
        when(wfMapper.selectById(WORKFLOW_ID)).thenReturn(wf);

        ToolCallback cb = tool.buildCallback(101L, WORKFLOW_ID);
        assertEquals(BoundDifyWorkflowTool.TOOL_NAME, cb.getToolDefinition().name());
        assertTrue(cb.getToolDefinition().description().contains("示例工作流"));
        assertTrue(cb.getToolDefinition().description().contains("sys.query"));
    }

    @Test
    void callPreparesAndExecutesPublishedRunWithChatOrigin() {
        DifyWorkflowService service = mock(DifyWorkflowService.class);
        DifyWorkflowMapper wfMapper = mock(DifyWorkflowMapper.class);
        DifyWorkflowRevisionMapper revMapper = mock(DifyWorkflowRevisionMapper.class);
        DifyWorkflowRunMapper runMapper = mock(DifyWorkflowRunMapper.class);
        ChatStreamTracker tracker = mock(ChatStreamTracker.class);
        BoundDifyWorkflowTool tool = new BoundDifyWorkflowTool(
                service, wfMapper, revMapper, runMapper, tracker, new ObjectMapper());
        when(wfMapper.selectById(WORKFLOW_ID)).thenReturn(new DifyWorkflowEntity());

        when(service.prepareRun(eq(7L), eq(WORKFLOW_ID), any(DifyWorkflowRunRequest.class)))
                .thenReturn(new DifyRunExecutionResponse(900L, "RUNNING", null, null, null, List.of(), 0L));
        when(service.executeStreamRun(eq(7L), eq(900L), any(DifyNodeEventSink.class), anyString(), any()))
                .thenAnswer(inv -> {
                    DifyNodeEventSink sink = inv.getArgument(2);
                    sink.nodeStart("n1", "llm", "模型节点");
                    sink.contentDelta("n1", "ok");
                    return new DifyRunExecutionResponse(900L, "COMPLETED", null, null,
                            "{\"answer\":\"ok\"}", List.of(), 0L);
                });

        ToolCallback cb = tool.buildCallback(101L, WORKFLOW_ID);
        ChatOrigin origin = ChatOrigin.web("conv-1", "alice", 7L, null, "http://localhost");
        ToolContext ctx = origin.toToolContext();
        String result = cb.call("{\"inputs_json\":\"{\\\"sys.query\\\":\\\"hi\\\"}\"}", ctx);

        assertEquals("{\"answer\":\"ok\"}", result);
        org.mockito.ArgumentCaptor<DifyWorkflowRunRequest> captor =
                org.mockito.ArgumentCaptor.forClass(DifyWorkflowRunRequest.class);
        verify(service).prepareRun(eq(7L), eq(WORKFLOW_ID), captor.capture());
        assertEquals("{\"sys.query\":\"hi\"}", captor.getValue().getInputsJson());
        assertEquals("conv-1", captor.getValue().getConversationId());
        verify(tracker).broadcastObject(eq("conv-1"), eq("node_start"), any());
    }

    @Test
    void waitingApprovalEmitsToolApprovalRequestedWithDifyPrefix() {
        DifyWorkflowService service = mock(DifyWorkflowService.class);
        DifyWorkflowMapper wfMapper = mock(DifyWorkflowMapper.class);
        DifyWorkflowRevisionMapper revMapper = mock(DifyWorkflowRevisionMapper.class);
        DifyWorkflowRunMapper runMapper = mock(DifyWorkflowRunMapper.class);
        ChatStreamTracker tracker = mock(ChatStreamTracker.class);
        BoundDifyWorkflowTool tool = new BoundDifyWorkflowTool(
                service, wfMapper, revMapper, runMapper, tracker, new ObjectMapper());
        DifyWorkflowEntity wf = new DifyWorkflowEntity();
        wf.setName("审批工作流");
        when(wfMapper.selectById(WORKFLOW_ID)).thenReturn(wf);
        when(service.prepareRun(anyLong(), eq(WORKFLOW_ID), any(DifyWorkflowRunRequest.class)))
                .thenReturn(new DifyRunExecutionResponse(901L, "RUNNING", null, null, null, List.of(), 0L));
        when(service.executeStreamRun(anyLong(), eq(901L), any(DifyNodeEventSink.class), anyString(), any()))
                .thenReturn(new DifyRunExecutionResponse(901L, "WAITING_APPROVAL", null, null, null, List.of(), 0L));
        var run = new vip.mate.workflow.dify.model.DifyWorkflowRunEntity();
        run.setPauseRef(555L);
        when(runMapper.selectById(901L)).thenReturn(run);

        ToolCallback cb = tool.buildCallback(101L, WORKFLOW_ID);
        String result = cb.call("{}", ChatOrigin.web("conv-2", "alice", 1L, null).toToolContext());

        assertTrue(result.contains(BoundDifyWorkflowTool.APPROVAL_ID_PREFIX + "555"));
        verify(tracker).broadcastObject(eq("conv-2"), eq("tool_approval_requested"), any());
    }
}
