package vip.mate.workflow.dify.service;

// 修改人:祝奔；时间：2026-12-25T01:45:09.264Z；修改原因/内容：新增专家-工作流递归环检测组件，构造工作流调用图并回溯环路径；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import vip.mate.agent.binding.model.AgentDifyWorkflowBinding;
import vip.mate.agent.binding.repository.AgentDifyWorkflowBindingMapper;
import vip.mate.agent.model.AgentEntity;
import vip.mate.agent.repository.AgentMapper;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;
import vip.mate.workflow.dify.model.DifyWorkflowRevisionEntity;
import vip.mate.workflow.dify.repository.DifyWorkflowMapper;
import vip.mate.workflow.dify.repository.DifyWorkflowRevisionMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 专家 ↔ Dify 工作流递归环检测器。
 *
 * <p>以工作流为节点构造有向调用图：边 {@code W_from → W_to} 当且仅当
 * {@code W_from} 的图内存在 agent 节点指向专家 {@code X}，且 {@code X} 当前绑定了
 * {@code W_to}。语义是「运行 W_from 时，其 agent 节点 X 会经方案 A 的绑定工具触发 W_to」。
 * 图上出现环即意味着专家对话与工作流互相调用会形成死循环。
 
 *
 * <p>两个入口共用同一套建图与 DFS 逻辑：
 * <ul>
 *   <li>{@link #detectCycleFrom}：compileDraft 时检测某工作流（用当前草稿图）可达的环；</li>
 *   <li>{@link #detectOnBind}：绑定时假设绑定成立，检测从目标工作流可达的环。</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DifyWorkflowCycleDetector {

    private final DifyWorkflowMapper workflowMapper;
    private final DifyWorkflowRevisionMapper revisionMapper;
    private final AgentDifyWorkflowBindingMapper bindingMapper;
    private final AgentMapper agentMapper;
    private final ObjectMapper objectMapper;

    /** 调用图的一条有向边，附带触发它的 agent 节点信息，用于拼环路径提示。 */
    private record Edge(long to, String label) {
    }

    /**
     * compileDraft 环检测：以当前草稿图作为目标工作流图，检测从该工作流出发可达的环。
     *
     * @return 可读环路径（如 {@code 工作流B →[agent:专家C] 工作流D →[agent:专家A] 工作流B}），无环返回 null
     */
    public String detectCycleFrom(long workspaceId, long workflowId, String draftGraphJson) {
        Map<Long, String> draftOverrides = new HashMap<>();
        draftOverrides.put(workflowId, draftGraphJson);
        Map<Long, List<Edge>> graph = buildCallGraph(workspaceId, draftOverrides, null);
        return findCycleReachable(graph, workflowId, nameOf(workflowId));
    }

    /**
     * 绑定时环检测：假设将 {@code agentId} 绑定到 {@code workflowId}（覆盖其原有绑定），
     * 检测从 {@code workflowId} 出发可达的环。
     *
     * <p>新增/变更的边均以 {@code workflowId} 为终点，因此任何新环必然经过且可从
     * {@code workflowId} 到达，从该点出发即可捕获所有由本次绑定引入的环。
     *
     * @return 可读环路径，无环返回 null
     */
    public String detectOnBind(long workspaceId, long agentId, long workflowId) {
        Map<Long, Long> bindingOverrides = new HashMap<>();
        bindingOverrides.put(agentId, workflowId);
        Map<Long, List<Edge>> graph = buildCallGraph(workspaceId, null, bindingOverrides);
        return findCycleReachable(graph, workflowId, nameOf(workflowId));
    }

    /** 构造工作流调用图；draftOverrides 覆盖指定工作流的图（compileDraft 用草稿），bindingOverrides 覆盖绑定关系（绑定预演用）。 */
    private Map<Long, List<Edge>> buildCallGraph(long workspaceId,
                                                 Map<Long, String> draftOverrides,
                                                 Map<Long, Long> bindingOverrides) {
        Map<Long, Long> agentToWorkflow = loadBindings(bindingOverrides);
        Map<Long, String> agentNames = loadAgentNames();
        Map<Long, String> workflowNames = new HashMap<>();

        List<DifyWorkflowEntity> workflows = workflowMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<DifyWorkflowEntity>()
                        .eq(DifyWorkflowEntity::getWorkspaceId, workspaceId)
                        .and(w -> w.isNull(DifyWorkflowEntity::getDeleted).or().eq(DifyWorkflowEntity::getDeleted, 0)));
        Map<Long, String> graphByWorkflow = new HashMap<>();
        for (DifyWorkflowEntity wf : workflows) {
            Long id = wf.getId();
            if (id == null) continue;
            workflowNames.put(id, wf.getName() != null && !wf.getName().isBlank() ? wf.getName() : "工作流#" + id);
            String graphJson = draftOverrides != null && draftOverrides.containsKey(id)
                    ? draftOverrides.get(id)
                    : resolveGraphJson(wf);
            if (graphJson != null && !graphJson.isBlank()) {
                graphByWorkflow.put(id, graphJson);
            }
        }

        Map<Long, List<Edge>> graph = new LinkedHashMap<>();
        graphByWorkflow.forEach((fromId, graphJson) -> {
            List<Edge> edges = new ArrayList<>();
            for (AgentRef ref : extractAgentRefs(graphJson)) {
                Long targetWorkflow = agentToWorkflow.get(ref.agentId());
                if (targetWorkflow == null || !graphByWorkflow.containsKey(targetWorkflow)) {
                    continue;
                }
                String agentName = agentNames.getOrDefault(ref.agentId(), "专家#" + ref.agentId());
                edges.add(new Edge(targetWorkflow, "agent:" + agentName));
            }
            graph.put(fromId, edges);
        });
        return graph;
    }

    /** 取工作流的实际执行图：优先发布快照，未发布回退草稿，与运行时语义一致。 */
    private String resolveGraphJson(DifyWorkflowEntity wf) {
        if (wf.getLatestRevisionId() != null) {
            DifyWorkflowRevisionEntity revision = revisionMapper.selectById(wf.getLatestRevisionId());
            if (revision != null && revision.getGraphJson() != null && !revision.getGraphJson().isBlank()) {
                return revision.getGraphJson();
            }
        }
        return wf.getDraftJson();
    }

    /** 读取全部绑定关系并应用覆盖（用于模拟本次绑定）。 */
    private Map<Long, Long> loadBindings(Map<Long, Long> overrides) {
        Map<Long, Long> map = new HashMap<>();
        List<AgentDifyWorkflowBinding> rows = bindingMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<AgentDifyWorkflowBinding>()
                        .and(w -> w.isNull(AgentDifyWorkflowBinding::getDeleted)
                                .or().eq(AgentDifyWorkflowBinding::getDeleted, 0)));
        for (AgentDifyWorkflowBinding row : rows) {
            if (row.getAgentId() != null && row.getWorkflowId() != null) {
                map.put(row.getAgentId(), row.getWorkflowId());
            }
        }
        if (overrides != null) {
            map.putAll(overrides);
        }
        return map;
    }

    private Map<Long, String> loadAgentNames() {
        Map<Long, String> map = new HashMap<>();
        List<AgentEntity> agents = agentMapper.selectList(null);
        for (AgentEntity agent : agents) {
            if (agent.getId() != null) {
                map.put(agent.getId(), agent.getName() != null ? agent.getName() : "专家#" + agent.getId());
            }
        }
        return map;
    }

    /** 从归一化图 JSON 中提取 agent 节点引用的专家 id 及节点信息。 */
    private List<AgentRef> extractAgentRefs(String graphJson) {
        List<AgentRef> refs = new ArrayList<>();
        try {
            JsonNode root = objectMapper.readTree(graphJson);
            JsonNode nodes = root.path("workflow").path("graph").path("nodes");
            if (!nodes.isArray()) {
                return refs;
            }
            for (JsonNode node : nodes) {
                JsonNode data = node.path("data");
                if (!"agent".equals(data.path("type").asText(""))) {
                    continue;
                }
                long agentId = data.path("agent_id").asLong(0L);
                if (agentId > 0) {
                    String title = data.path("title").asText("");
                    refs.add(new AgentRef(agentId, title));
                }
            }
        } catch (Exception e) {
            log.warn("解析工作流 agent 节点失败，跳过环检测: {}", e.getMessage());
        }
        return refs;
    }

    private record AgentRef(long agentId, String title) {
    }

    /** 从 start 出发做带路径栈的 DFS，回溯出首个环的可读路径。 */
    private String findCycleReachable(Map<Long, List<Edge>> graph, long start, String startFallbackName) {
        String name = nameOf(start);
        if (name == null) name = startFallbackName;
        List<Long> path = new ArrayList<>();
        List<Edge> pathEdges = new ArrayList<>();
        Map<Long, Integer> pathIndex = new HashMap<>();
        Set<Long> visited = new HashSet<>();
        return dfs(start, graph, name, path, pathEdges, pathIndex, visited);
    }

    private String dfs(long node, Map<Long, List<Edge>> graph, String startName,
                       List<Long> path, List<Edge> pathEdges, Map<Long, Integer> pathIndex, Set<Long> visited) {
        visited.add(node);
        pathIndex.put(node, path.size());
        path.add(node);
        for (Edge edge : graph.getOrDefault(node, List.of())) {
            Integer idx = pathIndex.get(edge.to());
            if (idx != null) {
                return formatCycle(path, pathEdges, idx, edge);
            }
            if (!visited.contains(edge.to())) {
                // pathEdges[i] 记录到达 path[i+1] 的边，与 path 保持对齐
                pathEdges.add(edge);
                String cycle = dfs(edge.to(), graph, startName, path, pathEdges, pathIndex, visited);
                if (cycle != null) return cycle;
                pathEdges.remove(pathEdges.size() - 1);
            }
        }
        path.remove(path.size() - 1);
        pathIndex.remove(node);
        return null;
    }

    private String formatCycle(List<Long> path, List<Edge> pathEdges, int cycleStart, Edge closingEdge) {
        StringBuilder sb = new StringBuilder();
        sb.append(nameOf(path.get(cycleStart)));
        for (int i = cycleStart + 1; i < path.size(); i++) {
            Edge e = pathEdges.get(i - 1);
            sb.append(" →[").append(e == null ? "?" : e.label()).append("] ").append(nameOf(path.get(i)));
        }
        sb.append(" →[").append(closingEdge.label()).append("] ").append(nameOf(path.get(cycleStart)));
        return sb.toString();
    }

    private String nameOf(long workflowId) {
        DifyWorkflowEntity wf = workflowMapper.selectById(workflowId);
        if (wf == null || wf.getName() == null || wf.getName().isBlank()) {
            return "工作流#" + workflowId;
        }
        return wf.getName();
    }
}
