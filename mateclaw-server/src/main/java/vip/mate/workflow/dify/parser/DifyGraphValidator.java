package vip.mate.workflow.dify.parser;

// 修改人:祝奔；时间：2026-12-09T02:06:19.635Z；修改原因/内容：第3步实现 Dify 图结构校验，输出诊断而非直接抛异常；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T09:11:09.856Z；修改原因/内容：编译阶段校验迭代节点的 iterator_selector 与 start_node_id；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T09:31:51.735Z；修改原因/内容：迭代节点缺少 output_selector 时给出编译警告；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T01:46:58.991Z；修改原因/内容：编译阶段校验专家节点的 agent_id 与提示词；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：编译阶段校验 MCP 节点的连接/方法配置与参数变量引用；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import vip.mate.workflow.dify.dto.DifyImportDiagnostic;

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 归一化后的图结构校验：节点唯一性、边端点、入口与出口。 */
public final class DifyGraphValidator {

    private DifyGraphValidator() {
    }

    public static void validate(JsonNode graph, String mode, List<DifyImportDiagnostic> diagnostics) {
        JsonNode nodes = graph.path("nodes");
        JsonNode edges = graph.path("edges");
        if (!nodes.isArray() || !edges.isArray()) {
            diagnostics.add(new DifyImportDiagnostic(
                    DifyImportDiagnostic.Severity.ERROR,
                    DifyImportDiagnostic.INVALID_SCHEMA,
                    null, null, "workflow.graph",
                    "graph 必须包含 nodes 与 edges 数组"));
            return;
        }

        Set<String> nodeIds = new HashSet<>();
        Set<String> nodeTypes = new HashSet<>();
        // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：收集迭代子节点 id 与 human 节点，校验人工审批不在迭代内且分支齐全；代码来源：AI生成
        Set<String> parentedNodeIds = new HashSet<>();
        for (JsonNode node : nodes) {
            String parentId = node.path("parentId").asText("");
            if (!parentId.isBlank()) {
                parentedNodeIds.add(node.path("id").asText(""));
            }
        }
        for (JsonNode node : nodes) {
            String id = node.path("id").asText("");
            String type = node.path("data").path("type").asText("");
            if (id.isBlank()) {
                diagnostics.add(new DifyImportDiagnostic(
                        DifyImportDiagnostic.Severity.ERROR,
                        DifyImportDiagnostic.INVALID_SCHEMA,
                        id, type, "id", "节点缺少 id"));
            } else if (!nodeIds.add(id)) {
                diagnostics.add(new DifyImportDiagnostic(
                        DifyImportDiagnostic.Severity.ERROR,
                        DifyImportDiagnostic.INVALID_SCHEMA,
                        id, type, "id", "节点 id 重复: " + id));
            }
            nodeTypes.add(type);
            if ("iteration".equals(type)) {
                JsonNode selector = node.path("data").path("iterator_selector");
                if (!selector.isArray() || selector.size() < 2) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.INVALID_SCHEMA,
                            id, type, "data.iterator_selector",
                            "iteration 需要配置 iterator_selector（至少 [节点id, 变量名]，且指向数组变量）"));
                }
                if (node.path("data").path("start_node_id").asText("").isBlank()) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.INVALID_SCHEMA,
                            id, type, "data.start_node_id",
                            "iteration 缺少 start_node_id"));
                }
                JsonNode outputSelector = node.path("data").path("output_selector");
                if (!outputSelector.isArray() || outputSelector.isEmpty()) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.WARNING,
                            DifyImportDiagnostic.INVALID_SCHEMA,
                            id, type, "data.output_selector",
                            "iteration 未配置 output_selector，运行时将默认输出当前 item"));
                }
            }
            if ("agent".equals(type)) {
                if (node.path("data").path("agent_id").asLong(0) <= 0) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.INVALID_SCHEMA,
                            id, type, "data.agent_id",
                            "agent 节点需要配置已启用的专家 agent_id"));
                }
                if (node.path("data").path("prompt").asText("").isBlank()) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.INVALID_SCHEMA,
                            id, type, "data.prompt",
                            "agent 节点需要配置用户提示词"));
                }
            }
            // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：human 节点校验：禁止迭代内、需配置待审产物来源、approve/reject 两条出边必须齐全；代码来源：AI生成
            if ("human".equals(type)) {
                if (parentedNodeIds.contains(id)) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.INVALID_SCHEMA,
                            id, type, "parentId",
                            "human 人工审批节点不支持放置在迭代容器内"));
                }
                JsonNode selector = node.path("data").path("material_selector");
                if (!selector.isArray() || selector.size() < 2) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.INVALID_SCHEMA,
                            id, type, "data.material_selector",
                            "human 节点需要配置待审产物来源（至少 [节点id, 变量名]）"));
                }
            }
            if ("mcp".equals(type)) {
                if (node.path("data").path("server_id").asText("").isBlank()) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.INVALID_SCHEMA,
                            id, type, "data.server_id",
                            "mcp 节点需要选择已启用的 MCP 连接"));
                }
                if (node.path("data").path("tool_name").asText("").isBlank()) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.INVALID_SCHEMA,
                            id, type, "data.tool_name",
                            "mcp 节点需要选择 MCP 方法"));
                }
            }
        }

        for (JsonNode edge : edges) {
            String source = edge.path("source").asText("");
            String target = edge.path("target").asText("");
            if (source.isBlank() || target.isBlank()) {
                diagnostics.add(new DifyImportDiagnostic(
                        DifyImportDiagnostic.Severity.ERROR,
                        DifyImportDiagnostic.INVALID_SCHEMA,
                        edge.path("id").asText(""), null, "edge",
                        "边缺少 source 或 target"));
            } else {
                if (!nodeIds.contains(source)) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.INVALID_SCHEMA,
                            source, null, "edge.source", "边引用了不存在的源节点: " + source));
                }
                if (!nodeIds.contains(target)) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.INVALID_SCHEMA,
                            target, null, "edge.target", "边引用了不存在目标节点: " + target));
                }
            }
        }

        // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：校验每个 human 节点的 approve/reject 出边，避免审批后无路可走；代码来源：AI生成
        for (JsonNode node : nodes) {
            if (!"human".equals(node.path("data").path("type").asText(""))) {
                continue;
            }
            String nodeId = node.path("id").asText("");
            Set<String> handles = new HashSet<>();
            for (JsonNode edge : edges) {
                if (nodeId.equals(edge.path("source").asText(""))) {
                    handles.add(edge.path("sourceHandle").asText("source"));
                }
            }
            if (!handles.contains("approve") || !handles.contains("reject")) {
                diagnostics.add(new DifyImportDiagnostic(
                        DifyImportDiagnostic.Severity.ERROR,
                        DifyImportDiagnostic.INVALID_SCHEMA,
                        nodeId, "human", "edges",
                        "human 节点必须同时连接 approve（通过）与 reject（驳回）两条分支"));
            }
        }

        // mcp 节点入参变量引用需指向存在的上游节点或系统变量，避免运行时才暴露缺失变量。
        for (JsonNode node : nodes) {
            String nodeId = node.path("id").asText("");
            if (!"mcp".equals(node.path("data").path("type").asText(""))) continue;
            JsonNode parameters = node.path("data").path("tool_parameters");
            if (!parameters.isObject()) continue;
            Iterator<Map.Entry<String, JsonNode>> iterator = parameters.fields();
            while (iterator.hasNext()) {
                Map.Entry<String, JsonNode> entry = iterator.next();
                JsonNode config = entry.getValue();
                if (!config.isObject() || !"variable".equals(config.path("value_type").asText(""))) continue;
                JsonNode selector = config.path("value_selector");
                String fieldPath = "data.tool_parameters." + entry.getKey() + ".value_selector";
                if (!selector.isArray() || selector.size() < 2) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.UNKNOWN_VARIABLE,
                            nodeId, "mcp", fieldPath,
                            "mcp 节点参数 " + entry.getKey() + " 需要绑定上游变量"));
                    continue;
                }
                String upstream = selector.get(0).asText("");
                if (!"sys".equals(upstream) && !"env".equals(upstream)
                        && !"conversation".equals(upstream) && !nodeIds.contains(upstream)) {
                    diagnostics.add(new DifyImportDiagnostic(
                            DifyImportDiagnostic.Severity.ERROR,
                            DifyImportDiagnostic.UNKNOWN_VARIABLE,
                            nodeId, "mcp", fieldPath,
                            "mcp 节点参数 " + entry.getKey() + " 引用了不存在的上游节点: " + upstream));
                }
            }
        }

        if (!nodeTypes.contains("start")) {
            diagnostics.add(new DifyImportDiagnostic(
                    DifyImportDiagnostic.Severity.ERROR,
                    DifyImportDiagnostic.INVALID_SCHEMA,
                    null, null, "workflow.graph.nodes",
                    "图中缺少 start 节点"));
        }
        boolean hasExit = nodeTypes.contains("end") || nodeTypes.contains("answer");
        if (!hasExit) {
            diagnostics.add(new DifyImportDiagnostic(
                    DifyImportDiagnostic.Severity.ERROR,
                    DifyImportDiagnostic.INVALID_SCHEMA,
                    null, null, "workflow.graph.nodes",
                    "mode=" + mode + " 的图缺少 end/answer 出口节点"));
        }
    }
}
