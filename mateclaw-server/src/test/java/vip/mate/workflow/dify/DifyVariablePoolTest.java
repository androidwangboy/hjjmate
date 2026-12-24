package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-09T02:23:49.070Z；修改原因/内容：第4步增加 VariablePool selector、模板渲染、类型推断与依赖分析测试；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vip.mate.workflow.dify.runtime.DifySegment;
import vip.mate.workflow.dify.runtime.DifySegmentType;
import vip.mate.workflow.dify.runtime.DifyVariablePool;
import vip.mate.workflow.dify.runtime.DifyVariableReferenceAnalyzer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 第 4 步交付物验证：Dify 原生 selector 的读写、模板渲染、类型与依赖分析。 */
class DifyVariablePoolTest {

    private ObjectMapper objectMapper;
    private DifyVariablePool pool;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        pool = new DifyVariablePool(objectMapper);
    }

    @Test
    void addGetAndNestedObjectAccess() throws Exception {
        pool.add(List.of("nodeA", "profile"), objectMapper.readTree(
                "{\"name\":\"Alice\",\"address\":{\"city\":\"Shenzhen\"}}"));

        assertEquals("Alice", pool.get(List.of("nodeA", "profile", "name")).text());
        assertEquals("Shenzhen", pool.get("nodeA.profile.address.city").text());
        assertNull(pool.get(List.of("nodeA", "profile", "missing")));
        assertNull(pool.get(List.of("unknown", "profile")));
    }

    @Test
    void arrayIndexAndEmptyArrayText() throws Exception {
        pool.add(List.of("nodeA", "items"), objectMapper.readTree("[\"a\",\"b\"]"));
        pool.add(List.of("nodeA", "empty"), objectMapper.readTree("[]"));

        assertEquals("b", pool.get(List.of("nodeA", "items", "1")).text());
        assertEquals("", pool.get(List.of("nodeA", "empty")).text());
    }

    @Test
    void reservedPrefixesAndTemplateRendering() throws Exception {
        pool.add("sys.query", "weather today");
        pool.add("env.API_KEY", "secret-value");
        pool.add("conversation.user", "Bob");

        List<String> missing = new ArrayList<>();
        String rendered = pool.renderTemplate(
                "Hi {{#conversation.user#}}! Q={{#sys.query#}} K={{#env.API_KEY#}} X={{#nodeZ.unknown#}}",
                missing);

        assertEquals("Hi Bob! Q=weather today K=secret-value X={{#nodeZ.unknown#}}", rendered);
        assertEquals(List.of("nodeZ.unknown"), missing);
    }

    @Test
    void poolCanBootstrapFromNormalizedGraph() throws Exception {
        JsonNode normalized = objectMapper.readTree("""
                {
                  "workflow": {
                    "environment_variables": [
                      {"name":"API_KEY","value":"abc","secret":true}
                    ],
                    "conversation_variables": [
                      {"name":"topic","value":"dify"}
                    ]
                  }
                }
                """);

        DifyVariablePool bootstrapped = DifyVariablePool.fromGraph(
                normalized, Map.of("query", "hello"), objectMapper);

        assertEquals("abc", bootstrapped.get("env.API_KEY").text());
        assertEquals(DifySegmentType.SECRET, bootstrapped.get("env.API_KEY").valueType());
        assertEquals("dify", bootstrapped.get("conversation.topic").text());
        assertEquals("hello", bootstrapped.get("sys.query").text());
    }

    @Test
    void segmentTypesAreInferredLikeDify() throws Exception {
        pool.add("nodeA.str", "text");
        pool.add("nodeA.num", 42);
        pool.add("nodeA.bool", true);
        pool.add("nodeA.obj", objectMapper.readTree("{\"k\":1}"));
        pool.add("nodeA.objects", objectMapper.readTree("[{\"k\":1}]"));
        pool.add("nodeA.nums", objectMapper.readTree("[1,2]"));

        assertEquals(DifySegmentType.STRING, pool.get("nodeA.str").valueType());
        assertEquals(DifySegmentType.INTEGER, pool.get("nodeA.num").valueType());
        assertEquals(DifySegmentType.BOOLEAN, pool.get("nodeA.bool").valueType());
        assertEquals(DifySegmentType.OBJECT, pool.get("nodeA.obj").valueType());
        assertEquals(DifySegmentType.ARRAY_OBJECT, pool.get("nodeA.objects").valueType());
        assertEquals(DifySegmentType.ARRAY_NUMBER, pool.get("nodeA.nums").valueType());
    }

    @Test
    void dependencyAnalysisFindsTemplatesAndExplicitSelectors() throws Exception {
        JsonNode nodeData = objectMapper.readTree("""
                {
                  "type": "llm",
                  "prompt_template": [
                    {"role":"user","text":"Q={{#nodeA.query#}} and {{#sys.query#}}"}
                  ],
                  "context": {"variable_selector": ["nodeB","result"]}
                }
                """);

        DifyVariableReferenceAnalyzer.DifyVariableReferences refs =
                DifyVariableReferenceAnalyzer.analyze(nodeData);

        assertTrue(refs.selectors().contains("nodeA.query"));
        assertTrue(refs.selectors().contains("nodeB.result"));
        assertTrue(refs.selectors().contains("sys.query"));
        assertEquals(2, refs.upstreamNodeIds().size());
        assertTrue(refs.upstreamNodeIds().contains("nodeA"));
        assertTrue(refs.upstreamNodeIds().contains("nodeB"));
        assertFalse(refs.upstreamNodeIds().contains("sys"));
    }

    @Test
    void addRejectsSelectorWithWrongLength() {
        assertThrows(IllegalArgumentException.class, () -> pool.add(List.of("only-one"), "value"));
        assertThrows(IllegalArgumentException.class,
                () -> pool.add(List.of("a", "b", "c"), "value"));
    }

    @Test
    void textRenderingMatchesDifySegmentRules() throws Exception {
        DifySegment object = DifySegment.of(objectMapper.readTree("{\"name\":\"张三\"}"));
        assertEquals("{\"name\":\"张三\"}", object.text());
        assertEquals("42", DifySegment.of(objectMapper.readTree("42")).text());
    }

    // 修改人:祝奔；时间：2026-12-24T06:16:05.664Z；修改原因/内容：增加节点标题引用变量的回退渲染测试，验证不影响按 id 渲染与其他节点；代码来源：AI生成
    @Test
    void titleFallbackRenderingOnlyAppliesToOptInMethod() throws Exception {
        JsonNode graph = objectMapper.readTree("""
                {"nodes":[
                  {"id":"code_abc123","data":{"type":"code","title":"code"}},
                  {"id":"cn_node_9","data":{"type":"code","title":"代码节点"}}
                ]}
                """);
        pool.indexNodeTitles(graph);
        pool.add("code_abc123.model", "gpt-4");
        pool.add("cn_node_9.plan", "中文模式");

        String template = "当前模式：{{#code.model#}}，{{#代码节点.plan#}}，直接引用：{{#code_abc123.model#}}，未知：{{#missing.x#}}";
        // 其他节点沿用原生 renderTemplate，标题引用保持原样
        assertEquals("当前模式：{{#code.model#}}，{{#代码节点.plan#}}，直接引用：gpt-4，未知：{{#missing.x#}}",
                pool.renderTemplate(template));
        // LLM 提示词按标题回退解析
        assertEquals("当前模式：gpt-4，中文模式，直接引用：gpt-4，未知：{{#missing.x#}}",
                pool.renderTemplateWithTitleFallback(template));
        // 迭代子图拷贝后依然保留标题索引
        assertEquals("当前模式：gpt-4，中文模式，直接引用：gpt-4，未知：{{#missing.x#}}",
                pool.copy().renderTemplateWithTitleFallback(template));
    }
}
