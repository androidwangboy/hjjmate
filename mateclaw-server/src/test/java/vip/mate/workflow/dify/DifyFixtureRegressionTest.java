package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-09T05:50:29.348Z；修改原因/内容：第12步用 Dify 原始夹具做端到端回归，覆盖 passthrough 与真实 iteration fixture；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T01:47:54.457Z；修改原因/内容：注册表增加专家节点端口参数并提供测试桩；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vip.mate.skill.runtime.SkillScriptExecutionService;
import vip.mate.workflow.dify.dto.DifyImportResult;
import vip.mate.workflow.dify.parser.DifyDslImporter;
import vip.mate.workflow.dify.parser.DifyDslParser;
import vip.mate.workflow.dify.runtime.*;
import vip.mate.workflow.dify.runtime.nodes.DifyNodeRegistries;
import vip.mate.workflow.dify.service.DifyModelMappingPort;
// 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：导入器新增 MCP 目录端口依赖，测试补空实现；代码来源：AI生成
import vip.mate.workflow.dify.service.DifyMcpCatalogPort;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** 第 12 步交付物验证：用 Dify 原始夹具跑通引擎（含真实 iteration 子图与 Code wrapper）。 */
class DifyFixtureRegressionTest {

    private static final Path FIXTURE_DIR = Path.of("src", "test", "resources", "dify", "fixtures");

    private ObjectMapper objectMapper;
    private DifyDslImporter importer;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        DifyModelMappingPort mapping = (workspaceId, provider, model) ->
                Optional.of(new DifyModelMappingPort.ResolvedModel(provider, 1L));
        DifyMcpCatalogPort mcpPort = (providerName, providerId, toolName) -> Optional.empty();
        importer = new DifyDslImporter(new DifyDslParser(objectMapper), mapping, mcpPort, objectMapper);
    }

    @Test
    void simplePassthroughFixtureRunsEndToEnd() throws Exception {
        DifyImportResult imported = importer.importDsl(fixture("simple_passthrough_workflow.yml"), 1L);
        DifyVariablePool pool = new DifyVariablePool(objectMapper);
        pool.add("sys.query", "hello");

        DifyRunResult result = run(imported, pool);
        assertTrue(result.succeeded(), result.errorMessage());
        assertEquals("hello", result.outputs().path("query").asText());
    }

    @Test
    void realIterationFixtureRunsWithCodeWrapper() throws Exception {
        DifyImportResult imported = importer.importDsl(
                fixture("array_iteration_formatting_workflow.yml"), 1L);
        DifyVariablePool pool = new DifyVariablePool(objectMapper);
        pool.add("sys.query", "iterate");

        DifyRunResult result = run(imported, pool);
        assertTrue(result.succeeded(), result.errorMessage());
        assertTrue(result.nodeExecutions().stream().anyMatch(
                record -> record.iterationIndex() != null && "template-transform".equals(record.nodeType())));
    }

    private DifyRunResult run(DifyImportResult imported, DifyVariablePool pool) throws Exception {
        JsonNode root = objectMapper.readTree(imported.graphJson());
        JsonNode graph = root.path("workflow").path("graph");
        DifyGraphConfig config = DifyGraphConfig.defaults();
        DifyNodeRegistry registry = DifyNodeRegistries.withIteration(
                DifyNodeRegistries.full(
                        (providerId, modelId, messages, params) -> "ok",
                        (workspaceId, provider, model) -> Optional.empty(),
                        request -> new DifyHttpPort.Response(200, "{}", Map.of()),
                        new DefaultDifyCodeExecutorPort(new SkillScriptExecutionService(), objectMapper),
                        (agentId, prompt, conversationId, workspaceId) ->
                                new DifyAgentPort.AgentReply("ok", "", Map.of()),
                        request -> new DifyKnowledgeRetrievalPort.RetrievalResult(java.util.List.of())),
                graph, config);
        return new DifyGraphEngine(graph, registry, pool, objectMapper, config, 1L, null, 1L).run();
    }

    private static String fixture(String name) throws Exception {
        return Files.readString(FIXTURE_DIR.resolve(name));
    }
}
