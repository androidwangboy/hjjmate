package vip.mate.workflow.dify.parser;

// 修改人:祝奔；时间：2026-12-09T02:06:19.635Z；修改原因/内容：第3步实现 Dify DSL YAML 解析，使用 SafeConstructor 防止任意类型反序列化；代码来源：AI生成

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.util.Map;

/** Dify DSL YAML -> Jackson JsonNode。未知字段原样保留，供后续归一化层处理。 */
@Component
public class DifyDslParser {

    private final ObjectMapper objectMapper;
    private final Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));

    public DifyDslParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ObjectNode parse(String yamlContent) {
        if (yamlContent == null || yamlContent.isBlank()) {
            throw new IllegalArgumentException("Dify DSL 内容为空");
        }
        Object loaded;
        try {
            loaded = yaml.load(yamlContent);
        } catch (Exception e) {
            throw new IllegalArgumentException("Dify DSL YAML 解析失败: " + e.getMessage(), e);
        }
        if (!(loaded instanceof Map<?, ?>)) {
            throw new IllegalArgumentException("Dify DSL 根节点必须是映射结构");
        }
        return objectMapper.valueToTree(loaded);
    }
}
