package vip.mate.workflow.dify.parser;

// 修改人:祝奔；时间：2026-12-09T02:06:19.635Z；修改原因/内容：第3步实现 Dify DSL 导入器：版本归一化、节点/边字段补齐、密钥脱敏、模型引用解析、结构化诊断；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:11:58.367Z；修改原因/内容：修正模型映射 Optional 解包逻辑；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：将 mcp 节点纳入导入白名单；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vip.mate.workflow.dify.dto.DifyImportDiagnostic;
import vip.mate.workflow.dify.dto.DifyImportResult;
// 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：导入器把 Dify MCP 类型 tool 节点转译为本系统 mcp 节点；代码来源：AI生成
import vip.mate.workflow.dify.service.DifyMcpCatalogPort;
import vip.mate.workflow.dify.service.DifyModelMappingPort;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    // 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：Dify MCP tool 节点转译常量与变量引用正则；代码来源：AI生成
    private static final String PROVIDER_TYPE_MCP = "mcp";
    private static final Pattern VARIABLE_REFERENCE = Pattern.compile("\\{\\{#([^#]+)#\\}\\}");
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
    // 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：注入 MCP 目录端口用于解析 tool 节点对应的本系统连接；代码来源：AI生成
    private final DifyMcpCatalogPort mcpCatalogPort;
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

            // 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：Dify MCP 工具节点转译为本系统 mcp 节点，避免被当作延期节点；代码来源：AI生成
            if ("tool".equals(type) && PROVIDER_TYPE_MCP.equals(nodeData.path("provider_type").asText("").trim())) {
                type = translateMcpTool(nodeData, nodeId, diagnostics);
            }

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
                    ObjectNode edgeObjData = (ObjectNode) edgeData;
                    // 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：tool→mcp 转译后同步边上的节点类型，避免前端仍按 tool 渲染；代码来源：AI生成
                    syncEdgeType(edgeObjData, "sourceType", nodeTypeById.get(source));
                    syncEdgeType(edgeObjData, "targetType", nodeTypeById.get(target));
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

    // 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：把 Dify MCP tool 节点转译为本系统 mcp 节点并解析连接、参数与 schema；代码来源：AI生成
    private String translateMcpTool(ObjectNode nodeData, String nodeId, List<DifyImportDiagnostic> diagnostics) {
        String toolName = nodeData.path("tool_name").asText("").trim();
        String providerName = nodeData.path("provider_name").asText("").trim();
        String providerId = nodeData.path("provider_id").asText("").trim();
        String description = nodeData.path("tool_description").asText("").trim();
        JsonNode paramSchemas = nodeData.path("paramSchemas");
        JsonNode toolParameters = nodeData.path("tool_parameters");

        nodeData.put("type", "mcp");
        nodeData.put("desc", description);
        nodeData.put("tool_name", toolName);
        nodeData.put("server_name", providerName);
        nodeData.set("tool_schema_snapshot", buildToolSchemaSnapshot(toolName, description, paramSchemas));
        nodeData.set("tool_parameters", translateToolParameters(toolParameters, paramSchemas));

        Optional<DifyMcpCatalogPort.ResolvedServer> resolved =
                mcpCatalogPort.resolve(providerName, providerId, toolName);
        if (resolved.isPresent()) {
            nodeData.put("server_id", String.valueOf(resolved.get().serverId()));
            nodeData.put("server_name", resolved.get().serverName());
        } else {
            // 不阻断导入：留空连接，进入编辑器后补选；编译阶段会提示必须选择已启用连接。
            nodeData.put("server_id", "");
            String source = providerName.isEmpty() ? providerId : providerName;
            diagnostics.add(new DifyImportDiagnostic(
                    DifyImportDiagnostic.Severity.WARNING,
                    DifyImportDiagnostic.MCP_TOOL_MAPPING_MISSING,
                    nodeId, "mcp", "data.server_id",
                    "MCP 工具 " + (toolName.isEmpty() ? nodeId : toolName)
                            + "（来源 " + (source.isEmpty() ? "未标注" : source) + "）未匹配到已启用的 MCP 连接，请在编辑器中补选连接"));
        }
        return "mcp";
    }

    /** 由 Dify paramSchemas 组装 mcp 节点的工具 schema 快照，供属性面板回显入参。 */
    private ObjectNode buildToolSchemaSnapshot(String toolName, String description, JsonNode paramSchemas) {
        ObjectNode snapshot = objectMapper.createObjectNode();
        snapshot.put("name", toolName);
        snapshot.put("description", description);
        ObjectNode inputSchema = snapshot.putObject("inputSchema");
        inputSchema.put("type", "object");
        ObjectNode properties = inputSchema.putObject("properties");
        ArrayNode required = inputSchema.putArray("required");
        if (paramSchemas != null && paramSchemas.isArray()) {
            for (JsonNode schema : paramSchemas) {
                String name = schema.path("name").asText("");
                if (name.isBlank()) continue;
                ObjectNode property = properties.putObject(name);
                property.put("type", schema.path("type").asText("string"));
                String desc = firstNonBlank(
                        schema.path("llm_description").asText(""),
                        schema.path("human_description").path("zh_Hans").asText(""));
                if (!desc.isBlank()) property.put("description", desc);
                if (schema.path("required").asBoolean(false)) required.add(name);
            }
        }
        return snapshot;
    }

    /** Dify tool_parameters → mcp tool_parameters：变量引用转 selector，常量按 schema 类型解析。 */
    private ObjectNode translateToolParameters(JsonNode params, JsonNode paramSchemas) {
        ObjectNode result = objectMapper.createObjectNode();
        if (params == null || !params.isObject()) return result;
        Iterator<Map.Entry<String, JsonNode>> iterator = params.fields();
        while (iterator.hasNext()) {
            Map.Entry<String, JsonNode> entry = iterator.next();
            String name = entry.getKey();
            JsonNode schema = findParamSchema(paramSchemas, name);
            String type = schema == null || schema.path("type").isMissingNode()
                    ? "string" : schema.path("type").asText("string");
            String description = schema == null ? "" : firstNonBlank(
                    schema.path("llm_description").asText(""),
                    schema.path("human_description").path("zh_Hans").asText(""));

            String text = extractParameterText(entry.getValue());
            ObjectNode config = result.putObject(name);
            config.put("type", type);
            config.put("required", schema != null && schema.path("required").asBoolean(false));
            config.put("description", description);
            Matcher matcher = text == null ? null : VARIABLE_REFERENCE.matcher(text.trim());
            if (matcher != null && matcher.matches()) {
                config.put("value_type", "variable");
                config.put("value", "");
                ArrayNode selector = config.putArray("value_selector");
                for (String part : matcher.group(1).split("\\.")) {
                    if (!part.isBlank()) selector.add(part.trim());
                }
            } else {
                config.put("value_type", "constant");
                config.set("value", parseParameterValue(text, type));
                config.putArray("value_selector");
            }
        }
        return result;
    }

    private static JsonNode findParamSchema(JsonNode paramSchemas, String name) {
        if (paramSchemas == null || !paramSchemas.isArray()) return null;
        for (JsonNode schema : paramSchemas) {
            if (name.equals(schema.path("name").asText(""))) return schema;
        }
        return null;
    }

    private static String extractParameterText(JsonNode raw) {
        if (raw == null || raw.isNull()) return null;
        if (raw.isTextual()) return raw.asText();
        if (raw.isObject()) {
            JsonNode value = raw.get("value");
            if (value == null || value.isNull()) return null;
            return value.isTextual() ? value.asText() : value.toString();
        }
        return raw.asText();
    }

    private JsonNode parseParameterValue(String text, String type) {
        JsonNodeFactory nodes = JsonNodeFactory.instance;
        if (text == null) return nodes.nullNode();
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return nodes.textNode("");
        try {
            switch (type) {
                case "number":
                case "integer":
                    return nodes.numberNode(new java.math.BigDecimal(trimmed));
                case "boolean":
                    return nodes.booleanNode(Boolean.parseBoolean(trimmed));
                case "object":
                case "array":
                    return objectMapper.readTree(trimmed);
                default:
                    return nodes.textNode(text);
            }
        } catch (Exception e) {
            return nodes.textNode(text);
        }
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return value;
        }
        return "";
    }

    private static void syncEdgeType(ObjectNode edgeData, String field, String nodeType) {
        if (nodeType == null || nodeType.isBlank()) {
            fillIfAbsent(edgeData, field, "");
            return;
        }
        if (!nodeType.equals(edgeData.path(field).asText(""))) {
            edgeData.put(field, nodeType);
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
