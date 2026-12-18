package vip.mate.workflow.dify.parser;

// 修改人:祝奔；时间：2026-12-09T02:06:19.635Z；修改原因/内容：第3步实现 Dify DSL 导出器，从归一化图生成版本 0.6.0 的 YAML；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.util.Map;

/** 归一化图 JSON -> Dify DSL 0.6.0 YAML；图结构（节点/边/handle）保持导入时的形态。 */
@Component
public class DifyDslExporter {

    private final ObjectMapper objectMapper;

    public DifyDslExporter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String export(String graphJson) {
        try {
            JsonNode normalized = objectMapper.readTree(graphJson);
            ObjectNode root = objectMapper.createObjectNode();
            root.put("version", DifyDslImporter.TARGET_DSL_VERSION);
            root.put("kind", "app");
            root.set("app", copyObject(normalized.path("app")));

            JsonNode dependencies = normalized.path("dependencies");
            root.set("dependencies", dependencies.isArray()
                    ? dependencies.deepCopy() : objectMapper.createArrayNode());

            ObjectNode workflow = objectMapper.createObjectNode();
            workflow.set("conversation_variables", copyArray(normalized.path("workflow").path("conversation_variables")));
            workflow.set("environment_variables", copyArray(normalized.path("workflow").path("environment_variables")));
            workflow.set("features", copyObject(normalized.path("workflow").path("features")));
            workflow.set("graph", copyObject(normalized.path("workflow").path("graph")));
            root.set("workflow", workflow);

            DumperOptions options = new DumperOptions();
            options.setAllowUnicode(true);
            options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
            Map<String, Object> payload = objectMapper.convertValue(root, Map.class);
            return new Yaml(options).dump(payload);
        } catch (Exception e) {
            throw new IllegalStateException("Dify DSL 导出失败: " + e.getMessage(), e);
        }
    }

    private JsonNode copyObject(JsonNode node) {
        return node.isObject() ? node.deepCopy() : objectMapper.createObjectNode();
    }

    private JsonNode copyArray(JsonNode node) {
        return node.isArray() ? node.deepCopy() : objectMapper.createArrayNode();
    }
}
