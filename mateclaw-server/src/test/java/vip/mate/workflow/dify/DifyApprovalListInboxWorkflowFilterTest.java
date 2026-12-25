package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-25T10:30:39.041Z；修改原因/内容：新增单测验证待审批列表按流程 id 过滤；代码来源：AI生成

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vip.mate.workflow.dify.model.DifyPauseStateEntity;
import vip.mate.workflow.dify.repository.DifyNodeExecutionMapper;
import vip.mate.workflow.dify.repository.DifyPauseStateMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRunMapper;
import vip.mate.workflow.dify.service.DifyApprovalService;
import vip.mate.workflow.dify.service.DifyModelMappingPort;
import vip.mate.workflow.dify.service.DifyWorkflowService;
import vip.mate.workflow.runtime.PayloadStore;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 待审批列表：按 workflowId 过滤条件进入查询；为空时不限定流程。 */
class DifyApprovalListInboxWorkflowFilterTest {

    private static final long WS = 1L;

    private DifyPauseStateMapper pauseMapper;
    private DifyApprovalService service;

    // 修改人:祝奔；时间：2026-12-25T10:49:19.186Z；修改原因/内容：初始化 MyBatis-Plus Lambda 列缓存；代码来源：AI生成
    @BeforeAll
    static void initMyBatisPlusCache() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new Configuration(), ""),
                DifyPauseStateEntity.class);
    }

    @BeforeEach
    void setUp() {
        pauseMapper = mock(DifyPauseStateMapper.class);
        service = new DifyApprovalService(
                pauseMapper, mock(DifyWorkflowRunMapper.class), mock(DifyWorkflowMapper.class),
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
        // 让 selectPage 原样返回传入的分页对象，避免空指针。
        when(pauseMapper.selectPage(any(), any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void listInbox_filtersByWorkflowId_whenProvided() {
        service.listInbox(WS, 301L, "alice", null, null, null, 1, 15);

        ArgumentCaptor<LambdaQueryWrapper> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(pauseMapper).selectPage(any(), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        Map<String, Object> params = captor.getValue().getParamNameValuePairs();
        assertTrue(sql.contains("workflow_id"), "查询应包含 workflow_id 条件: " + sql);
        assertTrue(params.containsValue(301L), "查询参数应包含 workflowId=301: " + params);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void listInbox_doesNotFilterWorkflow_whenWorkflowIdIsNull() {
        service.listInbox(WS, null, "alice", null, null, null, 1, 15);

        ArgumentCaptor<LambdaQueryWrapper> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(pauseMapper).selectPage(any(), captor.capture());
        assertFalse(captor.getValue().getSqlSegment().contains("workflow_id"),
                "workflowId 为空时不应限定流程");
    }
}
