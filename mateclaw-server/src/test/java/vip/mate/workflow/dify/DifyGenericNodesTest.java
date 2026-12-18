package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-09T02:49:22.079Z；修改原因/内容：第6步增加九类通用节点的行为测试；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeRegistry;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.DifyVariablePool;
import vip.mate.workflow.dify.runtime.nodes.DifyNodeRegistries;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 第 6 步交付物验证：start/end/answer/if-else/template/aggregator/assigner/list-operator。 */
class DifyGenericNodesTest {

    private ObjectMapper objectMapper;
    private DifyVariablePool pool;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        pool = new DifyVariablePool(objectMapper);
    }

    @Test
    void defaultRegistryCoversAllFirstVersionNodes() {
        DifyNodeRegistry registry = DifyNodeRegistries.defaults();
        for (String type : List.of("start", "end", "answer", "if-else", "template-transform",
                "variable-aggregator", "assigner", "variable-assigner", "list-operator")) {
            assertTrue(registry.supports(type), "缺少节点: " + type);
        }
    }

    @Test
    void startOutputsSystemVariablesAndChecksRequired() throws Exception {
        pool.add("sys.query", "hello");
        DifyNode start = new vip.mate.workflow.dify.runtime.nodes.StartNode();

        DifyNodeResult ok = run(start, "{\"variables\":[{\"variable\":\"query\",\"required\":true}]}");
        assertEquals("hello", ok.outputs().path("query").asText());

        DifyNodeResult missing = run(start, "{\"variables\":[{\"variable\":\"absent\",\"required\":true}]}");
        assertEquals(DifyNodeResult.Status.FAILED, missing.status());
    }

    @Test
    void endCollectsConfiguredSelectors() throws Exception {
        pool.add("llm.answer", "done");
        DifyNodeResult result = run(new vip.mate.workflow.dify.runtime.nodes.EndNode(),
                "{\"outputs\":[{\"variable\":\"result\",\"value_selector\":[\"llm\",\"answer\"]}]}");
        assertEquals("done", result.outputs().path("result").asText());
    }

    @Test
    void answerRendersTemplate() throws Exception {
        pool.add("llm.answer", "A");
        DifyNodeResult result = run(new vip.mate.workflow.dify.runtime.nodes.AnswerNode(),
                "{\"answer\":\"Answer: {{#llm.answer#}}\"}");
        assertEquals("Answer: A", result.outputs().path("answer").asText());
        assertTrue(result.outputs().path("files").isArray());
    }

    @Test
    void ifElseEvaluatesCasesWithShortCircuit() throws Exception {
        pool.add("start.query", "hello world");
        DifyNodeResult result = run(new vip.mate.workflow.dify.runtime.nodes.IfElseNode(), """
                {"cases":[
                  {"case_id":"greet","logical_operator":"and","conditions":[
                    {"variable_selector":["start","query"],"comparison_operator":"contains","value":"world"}
                  ]},
                  {"case_id":"other","logical_operator":"or","conditions":[
                    {"variable_selector":["start","query"],"comparison_operator":"is","value":"x"}
                  ]}
                ]}
                """);
        assertEquals("greet", result.selectedHandle());
        assertTrue(result.outputs().path("result").asBoolean());
    }

    // 修改人:祝奔；时间：2026-12-14T07:52:13.714Z；修改原因/内容：覆盖单个分支内多条件 AND/OR 组合及缺省按 AND 的行为；代码来源：AI生成
    @Test
    void ifElseCaseSupportsAndOrLogicalOperator() throws Exception {
        pool.add("start.a", "yes");
        pool.add("start.b", "no");

        DifyNodeResult andResult = run(new vip.mate.workflow.dify.runtime.nodes.IfElseNode(), """
                {"cases":[{"case_id":"and-case","logical_operator":"and","conditions":[
                  {"variable_selector":["start","a"],"comparison_operator":"is","value":"yes"},
                  {"variable_selector":["start","b"],"comparison_operator":"is","value":"yes"}
                ]}]}
                """);
        assertEquals("false", andResult.selectedHandle());
        assertFalse(andResult.outputs().path("result").asBoolean());

        DifyNodeResult orResult = run(new vip.mate.workflow.dify.runtime.nodes.IfElseNode(), """
                {"cases":[{"case_id":"or-case","logical_operator":"or","conditions":[
                  {"variable_selector":["start","a"],"comparison_operator":"is","value":"no"},
                  {"variable_selector":["start","b"],"comparison_operator":"is","value":"no"}
                ]}]}
                """);
        assertEquals("or-case", orResult.selectedHandle());
        assertTrue(orResult.outputs().path("result").asBoolean());

        DifyNodeResult defaultResult = run(new vip.mate.workflow.dify.runtime.nodes.IfElseNode(), """
                {"cases":[{"case_id":"default-case","conditions":[
                  {"variable_selector":["start","a"],"comparison_operator":"is","value":"yes"},
                  {"variable_selector":["start","b"],"comparison_operator":"is","value":"yes"}
                ]}]}
                """);
        assertEquals("false", defaultResult.selectedHandle());
        assertFalse(defaultResult.outputs().path("result").asBoolean());
    }

    @Test
    void ifElseLegacyConditionsUseTrueFalseHandles() throws Exception {
        pool.add("start.count", 2);
        DifyNodeResult result = run(new vip.mate.workflow.dify.runtime.nodes.IfElseNode(), """
                {"logical_operator":"and","conditions":[
                  {"variable_selector":["start","count"],"comparison_operator":">","value":"5"}
                ]}
                """);
        assertEquals("false", result.selectedHandle());
        assertFalse(result.outputs().path("result").asBoolean());
    }

    @Test
    void templateTransformRendersJinjaStyleVariables() throws Exception {
        pool.add("start.query", "Dify");
        DifyNodeResult result = run(new vip.mate.workflow.dify.runtime.nodes.TemplateTransformNode(), """
                {"variables":[{"variable":"q","value_selector":["start","query"]}],
                 "template":"Hi {{ q }}!"}
                """);
        assertEquals("Hi Dify!", result.outputs().path("output").asText());
    }

    @Test
    void variableAggregatorPicksFirstAvailableVariable() throws Exception {
        pool.add("a.v", "first");
        pool.add("b.v", "second");
        DifyNodeResult result = run(new vip.mate.workflow.dify.runtime.nodes.VariableAggregatorNode(), """
                {"variables":[["missing","v"],["a","v"],["b","v"]]}
                """);
        assertEquals("first", result.outputs().path("output").asText());
    }

    @Test
    void assignerSupportsAppendAndNumericOperations() throws Exception {
        pool.add("start.item", 3);
        pool.add("conversation.list", objectMapper.readTree("[1,2]"));
        DifyNode assigner = new vip.mate.workflow.dify.runtime.nodes.VariableAssignerNode("assigner");

        run(assigner, """
                {"items":[{"variable_selector":["conversation","list"],"input_type":"variable",
                  "operation":"append","value":["start","item"]}]}
                """);
        assertEquals(3, pool.get("conversation.list").value().size());
        assertEquals(3, pool.get("conversation.list").value().get(2).asInt());

        pool.add("conversation.count", 2);
        run(assigner, """
                {"items":[{"variable_selector":["conversation","count"],"input_type":"constant",
                  "operation":"+=","value":3}]}
                """);
        assertEquals(5.0, pool.get("conversation.count").value().asDouble());
    }

    @Test
    void legacyVariableAssignerOverwritesConversationVariable() throws Exception {
        pool.add("start.query", "new");
        DifyNode legacy = new vip.mate.workflow.dify.runtime.nodes.VariableAssignerNode("variable-assigner");
        run(legacy, """
                {"assigned_variable_selector":["conversation","name"],
                 "input_variable_selector":["start","query"],"write_mode":"over-write"}
                """);
        assertEquals("new", pool.get("conversation.name").text());
    }

    @Test
    void listOperatorFiltersOrdersAndLimits() throws Exception {
        pool.add("node.items", objectMapper.readTree("""
                [{"name":"b","score":3},{"name":"a","score":1},{"name":"c","score":2}]
                """));
        DifyNodeResult result = run(new vip.mate.workflow.dify.runtime.nodes.ListOperatorNode(), """
                {"variable":["node","items"],
                 "filter_by":{"enabled":true,"conditions":[
                   {"key":"score","comparison_operator":">","value":"1"}]},
                 "extract_by":{"enabled":false,"serial":"1"},
                 "order_by":{"enabled":true,"key":"score","value":"asc"},
                 "limit":{"enabled":true,"size":2}}
                """);
        assertEquals(2, result.outputs().path("result").size());
        assertEquals(2, result.outputs().path("first_record").path("score").asInt());
        assertEquals("c", result.outputs().path("first_record").path("name").asText());
        assertEquals("b", result.outputs().path("last_record").path("name").asText());
    }

    private DifyNodeResult run(DifyNode node, String dataJson) throws Exception {
        JsonNode data = objectMapper.readTree(dataJson);
        return node.execute(new DifyNodeContext("n1", node.type(), data, pool, 1L, null, null));
    }
}
