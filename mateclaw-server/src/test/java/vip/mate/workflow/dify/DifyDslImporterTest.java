package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-09T02:09:30.936Z；修改原因/内容：第3步增加 DSL 导入导出、版本归一化、诊断与往返一致性测试；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:10:00.000Z；修改原因/内容：改用 record 访问器读取诊断字段；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import vip.mate.workflow.dify.dto.DifyImportDiagnostic;
import vip.mate.workflow.dify.dto.DifyImportResult;
import vip.mate.workflow.dify.parser.DifyDslExporter;
import vip.mate.workflow.dify.parser.DifyDslImporter;
import vip.mate.workflow.dify.parser.DifyDslParser;
import vip.mate.workflow.dify.service.DifyModelMappingPort;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 第 3 步交付物验证：导入 27 个基准夹具、诊断、归一化与 DSL 0.6.0 往返。 */
class DifyDslImporterTest {

    private static final Path FIXTURE_DIR = Path.of("src", "test", "resources", "dify", "fixtures");

    private ObjectMapper objectMapper;
    private DifyDslImporter importer;
    private DifyDslExporter exporter;
    private boolean mappingAvailable;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        DifyModelMappingPort port = (workspaceId, provider, model) -> mappingAvailable
                ? Optional.of(new DifyModelMappingPort.ResolvedModel(provider, 1L))
                : Optional.empty();
        importer = new DifyDslImporter(new DifyDslParser(objectMapper), port, objectMapper);
        exporter = new DifyDslExporter(objectMapper);
        mappingAvailable = true;
    }

    @Test
    void allFixturesImportIntoNormalizedGraph() throws Exception {
        int count = 0;
        try (var paths = Files.list(FIXTURE_DIR)) {
            for (Path path : paths.filter(p -> p.getFileName().toString().endsWith(".yml")).sorted().toList()) {
                DifyImportResult result = importer.importDsl(Files.readString(path), 1L);
                JsonNode graph = objectMapper.readTree(result.graphJson());
                assertEquals("0.6.0", graph.path("version").asText(), path.getFileName().toString());
                assertTrue(graph.path("workflow").path("graph").path("nodes").isArray());
                assertTrue(graph.path("workflow").path("graph").path("edges").isArray());
                assertNotNull(result.importedVersion());
                count++;
            }
        }
        assertEquals(27, count);
    }

    @Test
    void simplePassthroughImportsCleanly() throws Exception {
        DifyImportResult result = importer.importDsl(fixture("simple_passthrough_workflow.yml"), 1L);
        assertTrue(result.ok(), "simple passthrough 不应有错误诊断: " + result.errors());
        assertTrue(result.errors().isEmpty());
        assertEquals("0.3.1", result.importedVersion());
        assertEquals("workflow", result.mode());
        assertEquals("echo", result.appName());

        JsonNode graph = objectMapper.readTree(result.graphJson()).path("workflow").path("graph");
        assertEquals(2, graph.path("nodes").size());
        assertEquals(1, graph.path("edges").size());
    }

    @Test
    void legacyVariableAssignerIsNormalized() throws Exception {
        DifyImportResult result = importer.importDsl(
                fixture("synthetic_variable_assigner_legacy_workflow.yml"), 1L);
        JsonNode nodes = objectMapper.readTree(result.graphJson())
                .path("workflow").path("graph").path("nodes");
        boolean normalized = false;
        for (JsonNode node : nodes) {
            if ("assigner".equals(node.path("data").path("type").asText())) {
                normalized = true;
            }
        }
        assertTrue(normalized, "variable-assigner 应归一化为 assigner");
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.message().contains("variable-assigner")));
    }

    @Test
    void deferredNodeProducesExplicitError() throws Exception {
        DifyImportResult result = importer.importDsl(
                fixture("chatflow_time_tool_static_output_workflow.yml"), 1L);
        List<DifyImportDiagnostic> toolErrors = result.errors().stream()
                .filter(d -> "tool".equals(d.nodeType()))
                .toList();
        assertFalse(toolErrors.isEmpty(), "tool 节点必须显式报错");
        assertEquals(DifyImportDiagnostic.UNSUPPORTED_NODE, toolErrors.get(0).code());
        assertTrue(toolErrors.get(0).toString().contains("node="));
    }

    @Test
    void missingModelMappingProducesDiagnostic() throws Exception {
        mappingAvailable = false;
        DifyImportResult result = importer.importDsl(fixture("basic_llm_chat_workflow.yml"), 1L);
        assertTrue(result.errors().stream().anyMatch(
                d -> DifyImportDiagnostic.MODEL_MAPPING_MISSING.equals(d.code())));
    }

    @Test
    void secretVariableValueIsStripped() throws Exception {
        String yaml = """
                version: 0.6.0
                kind: app
                app:
                  name: secret-test
                  mode: workflow
                workflow:
                  conversation_variables: []
                  environment_variables:
                    - name: API_KEY
                      value: supersecret
                      secret: true
                      value_type: string
                  features: {}
                  graph:
                    nodes:
                      - id: start-1
                        data: {type: start, title: Start}
                      - id: end-1
                        data: {type: end, title: End}
                    edges:
                      - id: e1
                        source: start-1
                        target: end-1
                        sourceHandle: source
                        targetHandle: target
                """;
        DifyImportResult result = importer.importDsl(yaml, 1L);
        JsonNode variables = objectMapper.readTree(result.graphJson())
                .path("workflow").path("environment_variables");
        assertEquals("", variables.get(0).path("value").asText());
        assertTrue(result.warnings().stream().anyMatch(d -> d.message().contains("脱敏")));
    }

    @Test
    void exportRoundTripPreservesGraphStructure() throws Exception {
        String original = fixture("simple_passthrough_workflow.yml");
        DifyImportResult imported = importer.importDsl(original, 1L);
        String exportedYaml = exporter.export(imported.graphJson());

        Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
        Map<String, Object> exported = yaml.load(exportedYaml);
        assertEquals("0.6.0", String.valueOf(exported.get("version")));
        assertEquals("app", exported.get("kind"));

        DifyImportResult reImported = importer.importDsl(exportedYaml, 1L);
        JsonNode first = objectMapper.readTree(imported.graphJson()).path("workflow").path("graph");
        JsonNode second = objectMapper.readTree(reImported.graphJson()).path("workflow").path("graph");
        assertEquals(first.path("nodes").size(), second.path("nodes").size());
        assertEquals(first.path("edges").size(), second.path("edges").size());
        assertEquals(first.path("nodes").get(0).path("id").asText(),
                second.path("nodes").get(0).path("id").asText());
        assertEquals(first.path("edges").get(0).path("sourceHandle").asText(),
                second.path("edges").get(0).path("sourceHandle").asText());
    }

    private static String fixture(String name) throws Exception {
        return Files.readString(FIXTURE_DIR.resolve(name));
    }
}
