package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步实现 question-classifier 节点；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyLlmPort;
import vip.mate.workflow.dify.service.DifyModelMappingPort;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** question-classifier 节点：按类别提示词分类，命中类别 id 作为分支 handle。 */
public class QuestionClassifierNode extends AbstractLlmNode {

    public QuestionClassifierNode(DifyLlmPort llmPort, DifyModelMappingPort mappingPort) {
        super(llmPort, mappingPort);
    }

    @Override public String type() { return "question-classifier"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.BRANCH; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        Optional<DifyModelMappingPort.ResolvedModel> resolved = resolveModel(context);
        if (resolved.isEmpty()) {
            return DifyNodeResult.failed("模型未映射到工作区模型配置", "ModelMappingMissing");
        }

        String query = selectorText(context, context.nodeData().path("query_variable_selector"));
        JsonNode classes = context.nodeData().path("classes");
        if (!classes.isArray() || classes.isEmpty()) {
            return DifyNodeResult.failed("分类器缺少 classes 配置", "InvalidClassifier");
        }

        StringBuilder prompt = new StringBuilder();
        String instruction = render(context, context.nodeData().path("instruction").asText(""));
        if (!instruction.isBlank()) {
            prompt.append(instruction).append("\n\n");
        }
        prompt.append("把下面的问题归入以下类别之一，只输出类别名称或 id：\n");
        List<JsonNode> classList = new ArrayList<>();
        for (JsonNode clazz : classes) {
            classList.add(clazz);
            prompt.append("- ").append(render(context, clazz.path("name").asText("")))
                    .append(" (").append(clazz.path("id").asText("")).append(")\n");
        }
        prompt.append("\n问题：").append(query);

        String answer;
        try {
            answer = llmPort.chat(resolved.get().providerId(), resolved.get().modelId(),
                    buildMessages(context, "你是文本分类器。", prompt.toString()), completionParams(context));
        } catch (Exception e) {
            return DifyNodeResult.failed("分类模型调用失败: " + e.getMessage(), "ModelInvocationError");
        }

        String normalized = answer == null ? "" : answer.trim().toLowerCase(Locale.ROOT);
        String handle = "false";
        String categoryName = "";
        String categoryId = "";
        for (JsonNode clazz : classList) {
            String name = render(context, clazz.path("name").asText(""));
            String id = clazz.path("id").asText("");
            if (!name.isBlank() && normalized.contains(name.toLowerCase(Locale.ROOT))
                    || !id.isBlank() && normalized.contains(id.toLowerCase(Locale.ROOT))) {
                handle = id.isBlank() ? "true" : id;
                categoryName = name;
                categoryId = id;
                break;
            }
        }

        ObjectNode outputs = context.variablePool().objectNode();
        outputs.put("answer", answer == null ? "" : answer);
        outputs.put("category_name", categoryName);
        outputs.put("category_id", categoryId);
        return DifyNodeResult.success(outputs, handle);
    }
}
