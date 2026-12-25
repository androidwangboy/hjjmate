package vip.mate.agent.binding;

// 修改人:祝奔；时间：2026-12-25T02:45:00.000Z；修改原因/内容：新增单测：未发布 Dify 工作流不允许绑定专家；代码来源：AI生成

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import vip.mate.agent.binding.repository.AgentDifyWorkflowBindingMapper;
import vip.mate.agent.binding.repository.AgentProviderPreferenceMapper;
import vip.mate.agent.binding.repository.AgentSkillBindingMapper;
import vip.mate.agent.binding.repository.AgentToolBindingMapper;
import vip.mate.agent.binding.repository.AgentWikiKbBindingMapper;
import vip.mate.agent.binding.service.AgentBindingService;
import vip.mate.agent.model.AgentEntity;
import vip.mate.agent.repository.AgentMapper;
import vip.mate.skill.acp.AcpSkillBridge;
import vip.mate.skill.repository.SkillMapper;
import vip.mate.skill.runtime.SkillRuntimeService;
import vip.mate.tool.service.AvailableToolService;
import vip.mate.wiki.repository.WikiKnowledgeBaseMapper;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.repository.DifyWorkflowMapper;
import vip.mate.workflow.dify.service.DifyWorkflowCycleDetector;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 仅允许绑定已发布工作流：未发布（latestRevisionId 为空）时拒绝且不下写绑定行。 */
class AgentWorkflowBindingPublishGateTest {

    private static final long AGENT_ID = 11L;
    private static final long WORKFLOW_ID = 22L;
    private static final long WS = 1L;

    private AgentDifyWorkflowBindingMapper bindingMapper;
    private DifyWorkflowMapper workflowMapper;
    private DifyWorkflowCycleDetector cycleDetector;
    private AgentBindingService service;

    @BeforeEach
    void setUp() {
        AgentMapper agentMapper = mock(AgentMapper.class);
        AgentEntity agent = new AgentEntity();
        agent.setId(AGENT_ID);
        agent.setWorkspaceId(WS);
        when(agentMapper.selectById(AGENT_ID)).thenReturn(agent);

        workflowMapper = mock(DifyWorkflowMapper.class);
        bindingMapper = mock(AgentDifyWorkflowBindingMapper.class);
        cycleDetector = mock(DifyWorkflowCycleDetector.class);
        when(cycleDetector.detectOnBind(org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong())).thenReturn(null);
        when(bindingMapper.selectList(any())).thenReturn(List.of());

        service = new AgentBindingService(
                mock(AgentSkillBindingMapper.class),
                mock(AgentToolBindingMapper.class),
                mock(AgentProviderPreferenceMapper.class),
                mock(AgentWikiKbBindingMapper.class),
                mock(WikiKnowledgeBaseMapper.class),
                mock(SkillRuntimeService.class),
                mock(AvailableToolService.class),
                agentMapper,
                mock(SkillMapper.class),
                mock(AcpSkillBridge.class));
        ReflectionTestUtils.setField(service, "difyWorkflowBindingMapper", bindingMapper);
        ReflectionTestUtils.setField(service, "difyWorkflowMapper", workflowMapper);
        ReflectionTestUtils.setField(service, "difyWorkflowCycleDetector", cycleDetector);
    }

    @Test
    void unpublishedWorkflowIsRejectedWithoutWritingBinding() {
        DifyWorkflowEntity wf = workflow(WORKFLOW_ID, "草稿工作流", null);
        when(workflowMapper.selectById(WORKFLOW_ID)).thenReturn(wf);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.setWorkflowBinding(AGENT_ID, WORKFLOW_ID));
        assertTrue(ex.getMessage().contains("尚未发布"), "应提示尚未发布: " + ex.getMessage());
        verify(bindingMapper, never()).insert(any(vip.mate.agent.binding.model.AgentDifyWorkflowBinding.class));
    }

    @Test
    void publishedWorkflowCanBeBound() {
        DifyWorkflowEntity wf = workflow(WORKFLOW_ID, "已发布工作流", 99L);
        when(workflowMapper.selectById(WORKFLOW_ID)).thenReturn(wf);

        assertDoesNotThrow(() -> service.setWorkflowBinding(AGENT_ID, WORKFLOW_ID));
        verify(bindingMapper).insert(any(vip.mate.agent.binding.model.AgentDifyWorkflowBinding.class));
    }

    private static DifyWorkflowEntity workflow(long id, String name, Long latestRevisionId) {
        DifyWorkflowEntity wf = new DifyWorkflowEntity();
        wf.setId(id);
        wf.setName(name);
        wf.setWorkspaceId(WS);
        wf.setDeleted(0);
        wf.setLatestRevisionId(latestRevisionId);
        return wf;
    }
}
