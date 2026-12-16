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
// 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：导入器新增 MCP 目录端口依赖，补充 MCP tool 转译测试；代码来源：AI生成
import vip.mate.workflow.dify.service.DifyMcpCatalogPort;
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
    private boolean mcpAvailable;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        DifyModelMappingPort port = (workspaceId, provider, model) -> mappingAvailable
                ? Optional.of(new DifyModelMappingPort.ResolvedModel(provider, 1L))
                : Optional.empty();
        // 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：注入可控 MCP 目录端口，覆盖命中与未命中两种场景；代码来源：AI生成
        DifyMcpCatalogPort mcpPort = (providerName, providerId, toolName) -> mcpAvailable
                ? Optional.of(new DifyMcpCatalogPort.ResolvedServer(100L, "文书开发环境"))
                : Optional.empty();
        importer = new DifyDslImporter(new DifyDslParser(objectMapper), port, mcpPort, objectMapper);
        exporter = new DifyDslExporter(objectMapper);
        mappingAvailable = true;
        mcpAvailable = true;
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

    // 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：MCP tool 转译测试夹具：变量引用、常量、schema 与边类型；代码来源：AI生成
    private static final String MCP_TOOL_YAML = """
            app:
              name: mcp-import-demo
              mode: workflow
            kind: app
            version: 0.6.0
            workflow:
              environment_variables: []
              conversation_variables: []
              graph:
                nodes:
                - id: start-1
                  type: custom
                  position: {x: 0, y: 0}
                  data:
                    type: start
                    title: Start
                    variables: []
                - id: tool-1
                  type: custom
                  position: {x: 240, y: 0}
                  data:
                    type: tool
                    title: getPatientSign
                    provider_type: mcp
                    provider_name: 文书开发环境
                    provider_id: mcp-dev
                    tool_name: getPatientSign
                    tool_description: 获取患者体温单
                    paramSchemas:
                    - name: hospitalNumber
                      type: string
                      required: true
                      llm_description: 住院号
                    - name: age
                      type: number
                      required: false
                      llm_description: 年龄
                    tool_parameters:
                      hospitalNumber:
                        type: mixed
                        value: '{{#start-1.patientId#}}'
                      age:
                        type: mixed
                        value: '30'
                - id: end-1
                  type: custom
                  position: {x: 480, y: 0}
                  data:
                    type: end
                    title: End
                    outputs: []
                edges:
                - id: e1
                  source: start-1
                  target: tool-1
                  sourceHandle: source
                  targetHandle: target
                  data: {sourceType: start, targetType: tool}
                - id: e2
                  source: tool-1
                  target: end-1
                  sourceHandle: source
                  targetHandle: target
                  data: {sourceType: tool, targetType: end}
            """;

    // 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：验证 MCP tool 转译为 mcp 节点、连接匹配、参数引用与边类型同步；代码来源：AI生成
    @Test
    void mcpToolNodeTranslatedToMcpNode() throws Exception {
        DifyImportResult result = importer.importDsl(MCP_TOOL_YAML, 1L);
        assertTrue(result.errors().isEmpty(), "errors=" + result.errors());
        JsonNode graph = objectMapper.readTree(result.graphJson()).path("workflow").path("graph");
        JsonNode mcp = graph.path("nodes").get(1).path("data");
        assertEquals("mcp", mcp.path("type").asText());
        assertEquals("100", mcp.path("server_id").asText());
        assertEquals("文书开发环境", mcp.path("server_name").asText());
        assertEquals("getPatientSign", mcp.path("tool_name").asText());
        assertEquals("variable", mcp.path("tool_parameters").path("hospitalNumber").path("value_type").asText());
        assertEquals("start-1", mcp.path("tool_parameters").path("hospitalNumber").path("value_selector").get(0).asText());
        assertEquals("patientId", mcp.path("tool_parameters").path("hospitalNumber").path("value_selector").get(1).asText());
        assertEquals("constant", mcp.path("tool_parameters").path("age").path("value_type").asText());
        assertEquals(30, mcp.path("tool_parameters").path("age").path("value").asInt());
        assertEquals("住院号", mcp.path("tool_schema_snapshot").path("inputSchema")
                .path("properties").path("hospitalNumber").path("description").asText());
        assertEquals("mcp", graph.path("edges").get(0).path("data").path("targetType").asText());
        assertEquals("mcp", graph.path("edges").get(1).path("data").path("sourceType").asText());
    }

    // 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：验证连接未匹配时给出专用 WARNING、保留 mcp 节点且连接留空；代码来源：AI生成
    @Test
    void mcpToolWithoutMatchingServerWarnsAndKeepsNode() throws Exception {
        mcpAvailable = false;
        DifyImportResult result = importer.importDsl(MCP_TOOL_YAML, 1L);
        assertTrue(result.warnings().stream()
                .anyMatch(d -> DifyImportDiagnostic.MCP_TOOL_MAPPING_MISSING.equals(d.code())));
        JsonNode mcp = objectMapper.readTree(result.graphJson())
                .path("workflow").path("graph").path("nodes").get(1).path("data");
        assertEquals("mcp", mcp.path("type").asText());
        assertEquals("", mcp.path("server_id").asText());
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
