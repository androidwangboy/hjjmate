package vip.mate.workflow.dify.parser;

// 修改人:祝奔；时间：2026-12-09T02:06:19.635Z；修改原因/内容：第3步实现 Dify 图结构校验，输出诊断而非直接抛异常；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T09:11:09.856Z；修改原因/内容：编译阶段校验迭代节点的 iterator_selector 与 start_node_id；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T09:31:51.735Z；修改原因/内容：迭代节点缺少 output_selector 时给出编译警告；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T01:46:58.991Z；修改原因/内容：编译阶段校验专家节点的 agent_id 与提示词；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import vip.mate.workflow.dify.dto.DifyImportDiagnostic;

import java.util.HashSet;
import java.util.List;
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
