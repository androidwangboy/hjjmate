package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-25T01:45:09.264Z；修改原因/内容：新增专家-工作流递归环检测单元测试；代码来源：AI生成

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vip.mate.agent.binding.model.AgentDifyWorkflowBinding;
import vip.mate.agent.binding.repository.AgentDifyWorkflowBindingMapper;
import vip.mate.agent.model.AgentEntity;
import vip.mate.agent.repository.AgentMapper;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.repository.DifyWorkflowMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRevisionMapper;
import vip.mate.workflow.dify.service.DifyWorkflowCycleDetector;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 环检测核心逻辑：A 绑定 B（agent=C）、C 绑定 D（agent=A）构成环，
 * 绑定预演与 compileDraft 均应报出环路径；无环绑定与无环编译返回 null。
 */
class DifyWorkflowCycleDetectorTest {

    private static final long WS = 1L;
    private static final long AGENT_A = 101L;
    private static final long AGENT_C = 103L;
    private static final long AGENT_X = 999L; // 未绑定任何工作流的专家
    private static final long WF_B = 202L;
    private static final long WF_D = 204L;

    private DifyWorkflowMapper workflowMapper;
    private DifyWorkflowRevisionMapper revisionMapper;
    private AgentDifyWorkflowBindingMapper bindingMapper;
    private AgentMapper agentMapper;
    private DifyWorkflowCycleDetector detector;

    @BeforeEach
    void setUp() {
        workflowMapper = mock(DifyWorkflowMapper.class);
        revisionMapper = mock(DifyWorkflowRevisionMapper.class);
        bindingMapper = mock(AgentDifyWorkflowBindingMapper.class);
        agentMapper = mock(AgentMapper.class);
        detector = new DifyWorkflowCycleDetector(workflowMapper, revisionMapper,
                bindingMapper, agentMapper, new ObjectMapper());

        when(workflowMapper.selectList(any())).thenReturn(List.of(workflow(WF_B, "工作流B", AGENT_C), workflow(WF_D, "工作流D", AGENT_A)));
        when(workflowMapper.selectById(WF_B)).thenReturn(workflow(WF_B, "工作流B", AGENT_C));
        when(workflowMapper.selectById(WF_D)).thenReturn(workflow(WF_D, "工作流D", AGENT_A));
        when(agentMapper.selectList(null)).thenReturn(List.of(
                agent(AGENT_A, "专家A"), agent(AGENT_C, "专家C"), agent(AGENT_X, "专家X")));
        when(bindingMapper.selectList(any())).thenReturn(List.of(binding(AGENT_A, WF_B), binding(AGENT_C, WF_D)));
        when(revisionMapper.selectById(any())).thenReturn(null);
    }

    @Test
    void compileDraftReportsCycleAcrossTwoAgents() {
        String cycle = detector.detectCycleFrom(WS, WF_B, graphWithAgent(AGENT_C));
        assertTrue(cycle != null && cycle.contains("专家C") && cycle.contains("专家A")
                        && !cycle.contains("[?]"),
                "应报出含专家C与专家A的完整环路径：" + cycle);
    }

    @Test
    void bindingThatClosesCycleIsRejectedWithPath() {
        // 已有 A→B（B 的 agent=C）；D 的 agent=A；此时 C 尚未绑定，图无环。
        // 尝试绑定 C→D 将闭合 B→D→B 环，应被拒绝并给出环路径。
        when(bindingMapper.selectList(any())).thenReturn(List.of(binding(AGENT_A, WF_B)));
        String cycle = detector.detectOnBind(WS, AGENT_C, WF_D);
        assertTrue(cycle != null && cycle.contains("专家C") && cycle.contains("专家A")
                        && !cycle.contains("[?]"),
                "应报出本次绑定引入的环路径：" + cycle);
    }

    @Test
    void acyclicBindingReturnsNull() {
        // D 的 agent 指向未绑定的专家X，故绑定 C→D 后 B→D 无回边，不构成环。
        when(workflowMapper.selectList(any())).thenReturn(List.of(workflow(WF_B, "工作流B", AGENT_C), workflow(WF_D, "工作流D", AGENT_X)));
        when(workflowMapper.selectById(WF_D)).thenReturn(workflow(WF_D, "工作流D", AGENT_X));
        when(bindingMapper.selectList(any())).thenReturn(List.of(binding(AGENT_A, WF_B)));
        String cycle = detector.detectOnBind(WS, AGENT_C, WF_D);
        assertNull(cycle, "无环绑定不应报错");
    }

    private static DifyWorkflowEntity workflow(long id, String name, long agentId) {
        DifyWorkflowEntity wf = new DifyWorkflowEntity();
        wf.setId(id);
        wf.setName(name);
        wf.setWorkspaceId(WS);
        wf.setDeleted(0);
        wf.setDraftJson(graphWithAgent(agentId));
        return wf;
    }

    private static AgentEntity agent(long id, String name) {
        AgentEntity a = new AgentEntity();
        a.setId(id);
        a.setName(name);
        return a;
    }

    private static AgentDifyWorkflowBinding binding(long agentId, long workflowId) {
        AgentDifyWorkflowBinding row = new AgentDifyWorkflowBinding();
        row.setAgentId(agentId);
        row.setWorkflowId(workflowId);
        row.setDeleted(0);
        return row;
    }

    private static String graphWithAgent(long agentId) {
        return """
                {"workflow":{"graph":{"nodes":[
                  {"id":"start","data":{"type":"start","title":"开始"}},
                  {"id":"agent1","data":{"type":"agent","title":"专家节点","agent_id":%d}},
                  {"id":"end","data":{"type":"end","title":"结束"}}
                ],"edges":[]}}}
                """.formatted(agentId);
    }
}
