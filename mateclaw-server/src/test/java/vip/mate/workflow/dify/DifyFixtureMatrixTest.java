package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-09T01:42:38.956Z；修改原因/内容：第1步建立 Dify 原始夹具基线与节点测试矩阵，锁定导入版本范围和首版节点覆盖；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T01:46:59.927Z；修改原因/内容：适配当前 SnakeYAML 版本，SafeConstructor 需显式传入 LoaderOptions；代码来源：AI生成

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import vip.mate.workflow.dify.dto.DifyImportDiagnostic;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 第 1 步交付物：以 Dify 原始 DSL 为输入，验证兼容边界与首版节点覆盖。 */
class DifyFixtureMatrixTest {

    private static final Path FIXTURE_DIR = Path.of("src", "test", "resources", "dify", "fixtures");

    private static final Set<String> SUPPORTED_VERSIONS = Set.of("0.3.1", "0.4.0", "0.5.0", "0.6.0");
    private static final Set<String> SUPPORTED_MODES = Set.of("workflow", "advanced-chat");

    /** 首版 16 类节点，与修订稿第七节一致。 */
    // 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：知识检索节点已支持，测试清单同步移出延期节点；代码来源：AI生成
    private static final Set<String> FIRST_VERSION_NODES = Set.of(
            "start", "end", "answer", "llm", "if-else", "code", "http-request",
            "template-transform", "question-classifier", "parameter-extractor",
            "variable-aggregator", "variable-assigner", "assigner", "list-operator",
            "iteration", "iteration-start", "knowledge-retrieval");

    /** 明确延期、导入时必须报错的节点。 */
    private static final Set<String> DEFERRED_NODES = Set.of(
            "loop", "loop-start", "loop-end", "human-input", "document-extractor",
            "agent", "datasource", "tool");

    private record Fixture(String file, String version, String mode, Set<String> nodeTypes,
                           int nodeCount, int edgeCount, boolean hasConversationVariables) {
    }

    @Test
    void fixturesUseSupportedVersionsAndModes() throws Exception {
        List<Fixture> fixtures = loadFixtures();
        assertFalse(fixtures.isEmpty(), "夹具目录不应为空");

        for (Fixture f : fixtures) {
            assertTrue(SUPPORTED_VERSIONS.contains(f.version()),
                    f.file() + " 的版本 " + f.version() + " 不在 0.3.1–0.6.0 范围");
            assertTrue(SUPPORTED_MODES.contains(f.mode()),
                    f.file() + " 的 mode " + f.mode() + " 不是 workflow / advanced-chat");
            assertTrue(f.nodeCount() > 0, f.file() + " 缺少节点");
            assertTrue(f.edgeCount() > 0, f.file() + " 缺少边");
        }
    }

    @Test
    void everyFirstVersionNodeHasAtLeastOneFixture() throws Exception {
        Set<String> covered = new TreeSet<>();
        for (Fixture f : loadFixtures()) {
            covered.addAll(f.nodeTypes());
        }

        for (String nodeType : FIRST_VERSION_NODES) {
            assertTrue(covered.contains(nodeType),
                    "首版节点 " + nodeType + " 缺少基准夹具");
        }
    }

    @Test
    void noUnknownNodeTypesOutsideFirstVersionAndDeferredSets() throws Exception {
        Set<String> covered = new TreeSet<>();
        for (Fixture f : loadFixtures()) {
            covered.addAll(f.nodeTypes());
        }

        for (String nodeType : covered) {
            assertTrue(FIRST_VERSION_NODES.contains(nodeType) || DEFERRED_NODES.contains(nodeType),
                    "夹具中出现未分类节点类型: " + nodeType);
        }
    }

    @Test
    void advancedChatFixturesCoverAnswerAndConversationVariables() throws Exception {
        List<Fixture> advancedChat = loadFixtures().stream()
                .filter(f -> "advanced-chat".equals(f.mode()))
                .toList();
        assertFalse(advancedChat.isEmpty(), "缺少 advanced-chat 基准夹具");
        assertTrue(advancedChat.stream().anyMatch(f -> f.nodeTypes().contains("answer")),
                "advanced-chat 夹具应覆盖 answer 节点");

        boolean hasConversationVariables = advancedChat.stream()
                .anyMatch(Fixture::hasConversationVariables);
        assertTrue(hasConversationVariables,
                "advanced-chat 夹具应至少有一个声明 conversation_variables");
    }

    @Test
    void unsupportedNodeDiagnosticHasStableFormat() {
        String actual = DifyImportDiagnostic.unsupportedNode("node-42", "tool").toString();
        assertEquals("[DIFY_UNSUPPORTED_NODE] node=node-42 type=tool field=data.type - "
                + "节点类型 tool 不在首版支持范围，导入已终止", actual);
    }

    private static List<Fixture> loadFixtures() throws Exception {
        Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
        try (Stream<Path> paths = Files.list(FIXTURE_DIR)) {
            return paths.filter(p -> p.getFileName().toString().endsWith(".yml"))
                    .sorted()
                    .map(p -> readFixture(yaml, p))
                    .toList();
        }
    }

    @SuppressWarnings("unchecked")
    private static Fixture readFixture(Yaml yaml, Path path) {
        try (Reader reader = Files.newBufferedReader(path)) {
            Map<String, Object> root = yaml.load(reader);
            Map<String, Object> app = (Map<String, Object>) root.get("app");
            Map<String, Object> workflow = (Map<String, Object>) root.get("workflow");
            Map<String, Object> graph = (Map<String, Object>) workflow.get("graph");
            List<Map<String, Object>> nodes = (List<Map<String, Object>>) graph.get("nodes");
            List<Map<String, Object>> edges = (List<Map<String, Object>>) graph.get("edges");

            Set<String> nodeTypes = new TreeSet<>();
            for (Map<String, Object> node : nodes) {
                Map<String, Object> data = (Map<String, Object>) node.get("data");
                nodeTypes.add(String.valueOf(data.get("type")));
            }

            Object conversationVariables = workflow.get("conversation_variables");
            boolean hasConversationVariables = conversationVariables instanceof List<?> list && !list.isEmpty();

            return new Fixture(
                    path.getFileName().toString(),
                    String.valueOf(root.get("version")),
                    String.valueOf(app.get("mode")),
                    nodeTypes,
                    nodes.size(),
                    edges.size(),
                    hasConversationVariables);
        } catch (Exception e) {
            throw new IllegalStateException("无法解析夹具 " + path, e);
        }
    }
}
