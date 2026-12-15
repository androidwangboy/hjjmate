package vip.mate.workflow.dify.parser;

// 修改人:祝奔；时间：2026-12-09T02:06:19.635Z；修改原因/内容：第3步实现 Dify DSL 导入器：版本归一化、节点/边字段补齐、密钥脱敏、模型引用解析、结构化诊断；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:11:58.367Z；修改原因/内容：修正模型映射 Optional 解包逻辑；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：将 mcp 节点纳入导入白名单；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vip.mate.workflow.dify.dto.DifyImportDiagnostic;
import vip.mate.workflow.dify.dto.DifyImportResult;
import vip.mate.workflow.dify.service.DifyModelMappingPort;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Dify 原始 DSL -> 归一化图 JSON；兼容 0.3.1–0.6.0 导入，导出统一 0.6.0。 */
@Component
@RequiredArgsConstructor
public class DifyDslImporter {

    public static final String TARGET_DSL_VERSION = "0.6.0";
    private static final Set<String> SUPPORTED_VERSIONS = Set.of("0.3.1", "0.4.0", "0.5.0", "0.6.0");
    private static final Set<String> SUPPORTED_MODES = Set.of("workflow", "advanced-chat");

    // 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：knowledge-retrieval 已支持，移出延期节点并纳入支持清单；代码来源：AI生成
    private static final Set<String> FIRST_VERSION_NODES = Set.of(
            "start", "end", "answer", "llm", "if-else", "code", "http-request",
            "template-transform", "question-classifier", "parameter-extractor",
            "variable-aggregator", "variable-assigner", "assigner", "list-operator",
            "iteration", "iteration-start", "knowledge-retrieval", "mcp",
            // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：将 human 人工审批节点纳入已支持类型，避免导入时报未知节点；代码来源：AI生成
            "human");

    private static final Set<String> DEFERRED_NODES = Set.of(
            "loop", "loop-start", "loop-end", "human-input", "document-extractor",
            "agent", "datasource", "tool");

    private static final Set<String> MODEL_NODES = Set.of("llm", "question-classifier", "parameter-extractor");
    private static final ObjectNode DEFAULT_RETRY_CONFIG;

    static {
        ObjectMapper mapper = new ObjectMapper();
        DEFAULT_RETRY_CONFIG = mapper.createObjectNode();
        DEFAULT_RETRY_CONFIG.put("enabled", false);
        DEFAULT_RETRY_CONFIG.put("max_retries", 0);
        DEFAULT_RETRY_CONFIG.put("retry_interval", 0);
    }

    private final DifyDslParser parser;
    private final DifyModelMappingPort modelMappingPort;
    private final ObjectMapper objectMapper;

    public DifyImportResult importDsl(String yaml, long workspaceId) {
        ObjectNode root = parser.parse(yaml);
        List<DifyImportDiagnostic> diagnostics = new ArrayList<>();

        String importedVersion = root.path("version").asText("");
        if (!SUPPORTED_VERSIONS.contains(importedVersion)) {
            diagnostics.add(DifyImportDiagnostic.unsupportedVersion(importedVersion.isBlank() ? "<missing>" : importedVersion));
        }

        String kind = root.path("kind").asText("");
        if (!"app".equals(kind)) {
            diagnostics.add(warning(null, null, "kind", "kind 不是 app，导出时统一为 app"));
        }

        ObjectNode appNode = root.path("app").isObject()
                ? (ObjectNode) root.path("app").deepCopy()
                : objectMapper.createObjectNode();
        String mode = appNode.path("mode").asText("workflow");
        if (!SUPPORTED_MODES.contains(mode)) {
            diagnostics.add(new DifyImportDiagnostic(
                    DifyImportDiagnostic.Severity.ERROR,
                    DifyImportDiagnostic.INVALID_SCHEMA,
                    null, null, "app.mode", "不支持的 app mode: " + mode));
        }
        String appName = appNode.path("name").asText("dify-workflow");

        ObjectNode workflow = root.path("workflow").isObject()
                ? (ObjectNode) root.path("workflow").deepCopy()
                : objectMapper.createObjectNode();
        JsonNode graph = workflow.path("graph").isObject() ? workflow.path("graph") : objectMapper.createObjectNode();
        ObjectNode normalizedGraph = (ObjectNode) graph.deepCopy();

        Map<String, String> nodeTypeById = new HashMap<>();
        JsonNode nodes = normalizedGraph.path("nodes").isArray()
                ? normalizedGraph.path("nodes") : objectMapper.createArrayNode();

        for (JsonNode node : nodes) {
            if (!node.isObject()) {
                continue;
            }
            ObjectNode nodeObj = (ObjectNode) node;
            String nodeId = nodeObj.path("id").asText("");
            JsonNode data = nodeObj.path("data");
            if (!data.isObject()) {
                diagnostics.add(new DifyImportDiagnostic(
                        DifyImportDiagnostic.Severity.ERROR,
                        DifyImportDiagnostic.INVALID_SCHEMA,
                        nodeId, null, "data", "节点缺少 data 对象"));
                continue;
            }
            ObjectNode nodeData = (ObjectNode) data;
            String type = nodeData.path("type").asText("");

            if (DEFERRED_NODES.contains(type)) {
                diagnostics.add(DifyImportDiagnostic.unsupportedNode(nodeId, type));
            } else if (!FIRST_VERSION_NODES.contains(type)) {
                diagnostics.add(new DifyImportDiagnostic(
                        DifyImportDiagnostic.Severity.ERROR,
                        DifyImportDiagnostic.UNSUPPORTED_NODE,
                        nodeId, type, "data.type",
                        "未知节点类型 " + type + "，无法导入"));
            }

            if ("variable-assigner".equals(type)) {
                if (!"0.6.0".equals(importedVersion)) {
                    diagnostics.add(warning(nodeId, type, "data.type",
                            "旧版节点 variable-assigner 归一化为 assigner"));
                }
                nodeData.put("type", "assigner");
                type = "assigner";
            }
            nodeTypeById.put(nodeId, type);

            fillIfAbsent(nodeData, "desc", "");
            fillIfAbsent(nodeData, "version", "1");
            if (nodeData.path("retry_config").isMissingNode() || nodeData.path("retry_config").isNull()) {
                nodeData.set("retry_config", DEFAULT_RETRY_CONFIG.deepCopy());
            }

            if ("end".equals(type) && nodeData.path("outputs").isArray()) {
                for (JsonNode output : nodeData.path("outputs")) {
                    if (output.isObject() && output.path("value_type").isMissingNode()) {
                        ((ObjectNode) output).put("value_type", "string");
                        diagnostics.add(warning(nodeId, type, "data.outputs[].value_type",
                                "输出缺少 value_type，已按 string 补齐"));
                    }
                }
            }

            if (MODEL_NODES.contains(type)) {
                JsonNode model = nodeData.path("model");
                String provider = model.path("provider").asText("");
                String modelName = model.path("name").asText("");
                if (!provider.isBlank()) {
                    Optional<DifyModelMappingPort.ResolvedModel> resolved =
                            modelMappingPort.resolve(workspaceId, provider, modelName);
                    if (resolved.isEmpty()) {
                        diagnostics.add(new DifyImportDiagnostic(
                                DifyImportDiagnostic.Severity.ERROR,
                                DifyImportDiagnostic.MODEL_MAPPING_MISSING,
                                nodeId, type, "data.model",
                                "模型 " + provider + "/" + modelName + " 未映射到工作区模型配置"));
                    } else if (resolved.get().providerId() == null || resolved.get().modelId() == null) {
                        diagnostics.add(new DifyImportDiagnostic(
                                DifyImportDiagnostic.Severity.ERROR,
                                DifyImportDiagnostic.MODEL_MAPPING_MISSING,
                                nodeId, type, "data.model",
                                "模型 " + provider + "/" + modelName + " 映射不完整"));
                    }
                }
            }
        }

        if (normalizedGraph.path("edges").isArray()) {
            for (JsonNode edge : normalizedGraph.path("edges")) {
                if (!edge.isObject()) {
                    continue;
                }
                ObjectNode edgeObj = (ObjectNode) edge;
                String source = edgeObj.path("source").asText("");
                String target = edgeObj.path("target").asText("");
                JsonNode edgeData = edgeObj.path("data");
                if (edgeData.isObject()) {
                    fillIfAbsent((ObjectNode) edgeData, "sourceType", nodeTypeById.getOrDefault(source, ""));
                    fillIfAbsent((ObjectNode) edgeData, "targetType", nodeTypeById.getOrDefault(target, ""));
                }
            }
        }

        JsonNode environmentVariables = workflow.path("environment_variables");
        ArrayNode sanitizedEnvironment = objectMapper.createArrayNode();
        if (environmentVariables.isArray()) {
            for (JsonNode variable : environmentVariables) {
                ObjectNode copy = variable.isObject() ? (ObjectNode) variable.deepCopy()
                        : objectMapper.createObjectNode();
                if (copy.path("secret").asBoolean(false) && copy.has("value")) {
                    copy.put("value", "");
                    diagnostics.add(warning(null, null, "workflow.environment_variables",
                            "密钥变量 " + copy.path("name").asText("") + " 的值已脱敏"));
                }
                sanitizedEnvironment.add(copy);
            }
        }
        workflow.set("environment_variables", sanitizedEnvironment);

        ObjectNode normalizedRoot = objectMapper.createObjectNode();
        normalizedRoot.put("version", TARGET_DSL_VERSION);
        normalizedRoot.put("importedDslVersion", importedVersion);
        normalizedRoot.set("app", appNode);
        normalizedRoot.set("dependencies", root.path("dependencies").isArray()
                ? root.path("dependencies").deepCopy() : objectMapper.createArrayNode());
        workflow.set("graph", normalizedGraph);
        normalizedRoot.set("workflow", workflow);

        DifyGraphValidator.validate(normalizedGraph, mode, diagnostics);

        try {
            return new DifyImportResult(
                    objectMapper.writeValueAsString(normalizedRoot),
                    appName, mode, importedVersion, TARGET_DSL_VERSION, diagnostics);
        } catch (Exception e) {
            throw new IllegalStateException("归一化图 JSON 序列化失败", e);
        }
    }

    private static void fillIfAbsent(ObjectNode node, String field, String value) {
        if (node.path(field).isMissingNode() || node.path(field).isNull()) {
            node.put(field, value);
        }
    }

    private static DifyImportDiagnostic warning(String nodeId, String nodeType, String field, String message) {
        return new DifyImportDiagnostic(
                DifyImportDiagnostic.Severity.WARNING,
                DifyImportDiagnostic.INVALID_SCHEMA,
                nodeId, nodeType, field, message);
    }
}
