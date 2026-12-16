package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-16T02:59:06.415Z；修改原因/内容：回归测试：编译草稿时模型映射诊断按当前配置实时重算，修正模型后不再残留旧诊断；代码来源：AI生成

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;
import vip.mate.MateClawApplication;
import vip.mate.workflow.dify.api.dto.DifyWorkflowImportRequest;
import vip.mate.workflow.dify.dto.DifyImportDiagnostic;
import vip.mate.workflow.dify.dto.DifyImportResult;
import vip.mate.workflow.dify.service.DifyModelMappingPort;
import vip.mate.workflow.dify.service.DifyWorkflowService;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/** 编译草稿诊断实时性：模型映射修正后，导入期的过期诊断不应在编译期继续报错。 */
@SpringBootTest(
        classes = MateClawApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:dify_compile_diag_${random.uuid};MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "spring.ai.dashscope.api-key=test-key",
        "spring.main.web-application-type=none"
})
class DifyCompileDiagnosticsTest {

    @Autowired private DifyWorkflowService workflowService;
    @MockBean private DifyModelMappingPort modelMappingPort;

    @Test
    void staleModelMappingDiagnosticIsRecomputedAgainstCurrentGraph() {
        long workspaceId = 781L;
        // 导入时模型未映射 → 该诊断被固化进草稿的 _importDiagnostics。
        when(modelMappingPort.resolve(anyLong(), anyString(), anyString())).thenReturn(Optional.empty());
        DifyWorkflowImportRequest request = new DifyWorkflowImportRequest();
        request.setName("compile-diag");
        request.setYaml(LLM_YAML);
        long workflowId = workflowService.importDraft(workspaceId, request).getId();

        DifyImportResult afterImport = workflowService.compileDraft(workspaceId, workflowId);
        assertTrue(hasModelError(afterImport), "导入时模型未映射应报错");

        // 模型映射现已可用（等价于用户在编辑器里把模型改成已映射项）→ 编译期实时重算应清除旧诊断。
        when(modelMappingPort.resolve(anyLong(), anyString(), anyString()))
                .thenReturn(Optional.of(new DifyModelMappingPort.ResolvedModel("openai", 1L)));
        DifyImportResult afterFix = workflowService.compileDraft(workspaceId, workflowId);
        assertFalse(hasModelError(afterFix), "模型修正后编译不应残留过期的 MODEL_MAPPING_MISSING 诊断");

        // 反向验证：映射再次不可用时，实时校验仍能报出诊断，而非被无条件丢弃。
        when(modelMappingPort.resolve(anyLong(), anyString(), anyString())).thenReturn(Optional.empty());
        DifyImportResult afterBreak = workflowService.compileDraft(workspaceId, workflowId);
        assertTrue(hasModelError(afterBreak), "模型映射缺失时编译应实时报出诊断");
    }

    private static boolean hasModelError(DifyImportResult result) {
        return result.errors().stream()
                .anyMatch(d -> DifyImportDiagnostic.MODEL_MAPPING_MISSING.equals(d.code()));
    }

    private static final String LLM_YAML = """
            version: 0.6.0
            kind: app
            app:
              name: compile-diag
              mode: workflow
            workflow:
              conversation_variables: []
              environment_variables: []
              features: {}
              graph:
                nodes:
                  - id: start-1
                    type: custom
                    position: {x: 0, y: 0}
                    data: {type: start, title: Start, variables: []}
                  - id: llm-1
                    type: custom
                    position: {x: 240, y: 0}
                    data:
                      type: llm
                      title: LLM
                      model: {provider: openai, name: gpt-4}
                      prompt_template: [{role: user, text: hi}]
                  - id: end-1
                    type: custom
                    position: {x: 480, y: 0}
                    data: {type: end, title: End, outputs: []}
                edges:
                  - {id: e1, source: start-1, target: llm-1, sourceHandle: source, targetHandle: target, data: {sourceType: start, targetType: llm}}
                  - {id: e2, source: llm-1, target: end-1, sourceHandle: source, targetHandle: target, data: {sourceType: llm, targetType: end}}
            """;
}
