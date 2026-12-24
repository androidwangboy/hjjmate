package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:23:01.687Z；修改原因/内容：第4步实现 Java 版 VariablePool：selector 读写、嵌套访问、模板渲染与缺失变量收集；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:25:45.448Z；修改原因/内容：修复系统变量注入时的 Object 到 JsonNode 转换编译错误；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:28:11.140Z；修改原因/内容：读取两级 selector 时保留存储类型（如 SECRET），不重新推断；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T02:47:52.371Z；修改原因/内容：增加节点构造输出 JSON 的工厂方法；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:25:24.845Z；修改原因/内容：第9步增加保留 Segment 类型的变量池深拷贝；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
// 修改人:祝奔；时间：2026-12-17T05:08:30.990Z；修改原因/内容：运行详情入参按节点隔离，需记录本次运行实际读取的 selector；代码来源：AI生成
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dify 变量池。与 Pebble 子集完全独立，语法为 Dify 原生 {@code {{#node.var#}}}。
 * 存储只按前两级 selector（node_id, name）建索引，其余部分在读取时逐级下钻对象/数组。
 */
public class DifyVariablePool {

    public static final String SYSTEM = "sys";
    public static final String ENV = "env";
    public static final String CONVERSATION = "conversation";

    /** Dify 原生命名规则并允许节点 id 中的连字符，最多 16 级嵌套。 */
    public static final Pattern SELECTOR_PATTERN = Pattern.compile(
            "\\{\\{(#[a-zA-Z0-9_-]{1,64}(?:\\.[a-zA-Z_][a-zA-Z0-9_]{0,29}){1,16}#)\\}\\}");
    // 修改人:祝奔；时间：2026-12-24T06:16:05.664Z；修改原因/内容：LLM 提示词按节点标题插入变量，标题可能含中文，放宽首段字符以匹配标题；代码来源：AI生成
    /** 按节点标题回退解析时使用的宽松 selector 模式，仅覆盖 LLM 提示词渲染。 */
    private static final Pattern TITLE_FALLBACK_SELECTOR_PATTERN = Pattern.compile(
            "\\{\\{(#[^#\\r\\n]{1,512}#)\\}\\}");

    public record DifyVariable(List<String> selector, DifySegment segment) {
    }

    private final ObjectMapper objectMapper;
    // 修改人:祝奔；时间：2026-12-17T09:55:48.060Z；修改原因/内容：C1 并发安全——外层与内层 Map 均改用 ConcurrentHashMap，配合 computeIfAbsent 保证并行波次下读写原子且可见；代码来源：AI生成
    private final Map<String, Map<String, DifyVariable>> variables = new ConcurrentHashMap<>();
    // 修改人:祝奔；时间：2026-12-24T06:16:05.664Z；修改原因/内容：增加节点标题到节点 id 的只读索引，仅用于 LLM 提示词按标题引用变量时回退解析，不改变变量池按 id 赋值逻辑；代码来源：AI生成
    private final Map<String, String> titleToNodeId = new ConcurrentHashMap<>();
    // 修改人:祝奔；时间：2026-12-17T05:08:30.990Z；修改原因/内容：按线程记录单个节点执行期间实际读取的两级 selector，供运行详情仅展示本节点入参；代码来源：AI生成
    private final ThreadLocal<Set<String>> inputCapture = new ThreadLocal<>();

    public DifyVariablePool(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    // 修改人:祝奔；时间：2026-12-17T05:08:30.990Z；修改原因/内容：节点执行前开启入参采集，执行期间记录 get/getByPrefix 命中的 selector；代码来源：AI生成
    // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：C3 防御性清理——开启采集前先移除可能残留的旧集合，避免异常路径遗漏 endInputCapture 时污染本线程后续节点；代码来源：AI生成
    public void beginInputCapture() {
        inputCapture.remove();
        inputCapture.set(ConcurrentHashMap.newKeySet());
    }

    // 修改人:祝奔；时间：2026-12-17T05:08:30.990Z；修改原因/内容：节点执行后结束入参采集并返回实际读取的 selector 集合；代码来源：AI生成
    public Set<String> endInputCapture() {
        Set<String> captured = inputCapture.get();
        inputCapture.remove();
        return captured == null ? Set.of() : captured;
    }

    // 修改人:祝奔；时间：2026-12-17T05:08:30.990Z；修改原因/内容：记录一次变量读取，仅取前两级 selector 作为变量唯一键；代码来源：AI生成
    private void recordRead(List<String> selector) {
        Set<String> captured = inputCapture.get();
        if (captured == null || selector == null || selector.size() < 2) {
            return;
        }
        captured.add(selector.get(0) + "." + selector.get(1));
    }

    // 修改人:祝奔；时间：2026-12-17T05:08:30.990Z；修改原因/内容：按实际读取的 selector 过滤全量快照，仅保留本节点入参并沿用 secret 遮蔽；代码来源：AI生成
    public ObjectNode filterSnapshot(JsonNode full, Set<String> selectors) {
        ObjectNode root = objectMapper.createObjectNode();
        if (full == null || !full.isObject() || selectors == null || selectors.isEmpty()) {
            return root;
        }
        Iterator<Map.Entry<String, JsonNode>> groups = full.fields();
        while (groups.hasNext()) {
            Map.Entry<String, JsonNode> groupEntry = groups.next();
            JsonNode groupValue = groupEntry.getValue();
            if (!groupValue.isObject()) {
                continue;
            }
            ObjectNode groupNode = null;
            Iterator<Map.Entry<String, JsonNode>> vars = groupValue.fields();
            while (vars.hasNext()) {
                Map.Entry<String, JsonNode> varEntry = vars.next();
                if (!selectors.contains(groupEntry.getKey() + "." + varEntry.getKey())) {
                    continue;
                }
                if (groupNode == null) {
                    groupNode = root.putObject(groupEntry.getKey());
                }
                groupNode.set(varEntry.getKey(), varEntry.getValue().deepCopy());
            }
        }
        return root;
    }

    /** 新增变量：selector 必须恰好两级 [node_id, name]，与 Dify add() 一致。 */
    public void add(List<String> selector, Object value) {
        if (selector == null || selector.size() != 2) {
            throw new IllegalArgumentException("selector 必须恰好包含 [node_id, name] 两级");
        }
        JsonNode node = value instanceof JsonNode jsonNode ? jsonNode : objectMapper.valueToTree(value);
        JsonNode stored = node == null ? NullNode.getInstance() : node;
        DifyVariable variable = new DifyVariable(List.copyOf(selector), DifySegment.of(stored));
        variables.computeIfAbsent(selector.get(0), key -> new ConcurrentHashMap<>()).put(selector.get(1), variable);
    }

    public void add(String selector, Object value) {
        add(splitSelector(selector), value);
    }

    /** 深拷贝变量池，供迭代/循环子图创建独立运行上下文。 */
    public DifyVariablePool copy() {
        DifyVariablePool copy = new DifyVariablePool(objectMapper);
        // 修改人:祝奔；时间：2026-12-24T06:16:05.664Z；修改原因/内容：拷贝节点标题索引，保证迭代子图 LLM 节点同样能按标题解析提示词变量；代码来源：AI生成
        copy.titleToNodeId.putAll(titleToNodeId);
        variables.forEach((nodeId, nodeMap) -> nodeMap.forEach((name, variable) -> {
            DifySegment segment = variable.segment();
            JsonNode value = segment.value() == null ? null : segment.value().deepCopy();
            copy.add(List.of(nodeId, name), value, segment.valueType());
        }));
        return copy;
    }

    // 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：增加变量池快照，供节点执行记录保存入参上下文；代码来源：AI生成
    /** 当前变量池快照，按 [命名空间][变量名] 组织；用于调试详情展示节点执行时的入参。 */
    public ObjectNode snapshot() {
        ObjectNode root = objectMapper.createObjectNode();
        variables.forEach((group, nodeMap) -> {
            ObjectNode groupNode = root.putObject(group);
            nodeMap.forEach((name, variable) -> {
                // 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：入参快照遮蔽 secret 变量，避免调试详情泄露密钥；代码来源：AI生成
                JsonNode value = variable.segment().valueType() == DifySegmentType.SECRET
                        ? objectMapper.getNodeFactory().textNode("***")
                        : (variable.segment().value() == null
                            ? NullNode.getInstance() : variable.segment().value().deepCopy());
                groupNode.set(name, value);
            });
        });
        return root;
    }

    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：增加保留 Segment 类型的完整快照与恢复，供人工审批断点续跑；代码来源：AI生成
    /**
     * 完整快照：与 {@link #snapshot()} 不同，不遮蔽 secret，且保留每个变量的 Segment 类型。
     * 结构为 [{group, name, type, value}]，便于跨请求重建同一变量池。
     */
    public ArrayNode checkpoint() {
        ArrayNode array = objectMapper.createArrayNode();
        variables.forEach((group, nodeMap) -> nodeMap.forEach((name, variable) -> {
            ObjectNode item = array.addObject();
            item.put("group", group);
            item.put("name", name);
            item.put("type", variable.segment().valueType().name());
            JsonNode value = variable.segment().value();
            item.set("value", value == null ? NullNode.getInstance() : value.deepCopy());
        }));
        return array;
    }

    /** 从 {@link #checkpoint()} 的结构重建变量池；会清空当前内容。 */
    public void restore(JsonNode checkpoint) {
        variables.clear();
        if (checkpoint == null || !checkpoint.isArray()) {
            return;
        }
        checkpoint.forEach(item -> {
            String group = item.path("group").asText("");
            String name = item.path("name").asText("");
            if (group.isBlank() || name.isBlank()) {
                return;
            }
            String typeName = item.path("type").asText("");
            DifySegmentType type;
            try {
                type = typeName.isBlank() ? null : DifySegmentType.valueOf(typeName);
            } catch (IllegalArgumentException e) {
                type = null;
            }
            JsonNode value = item.path("value");
            if (type == null) {
                add(List.of(group, name), value);
            } else {
                add(List.of(group, name), value, type);
            }
        });
    }

    /** 供节点构造输出 JSON 的便捷工厂。 */
    public ObjectNode objectNode() {
        return objectMapper.createObjectNode();
    }

    public ArrayNode arrayNode() {
        return objectMapper.createArrayNode();
    }

    public NullNode nullNode() {
        return NullNode.getInstance();
    }

    public boolean has(List<String> selector) {
        if (selector == null || selector.size() < 2) {
            return false;
        }
        Map<String, DifyVariable> nodeMap = variables.get(selector.get(0));
        return nodeMap != null && nodeMap.containsKey(selector.get(1));
    }

    /** 读取变量；支持 selector 后续路径访问对象字段与数组下标。未找到返回 null。 */
    public DifySegment get(List<String> selector) {
        // 修改人:祝奔；时间：2026-12-17T05:08:30.990Z；修改原因/内容：入参采集开启时记录本次读取的变量，用于仅展示节点自身入参；代码来源：AI生成
        recordRead(selector);
        if (selector == null || selector.size() < 2) {
            return null;
        }
        Map<String, DifyVariable> nodeMap = variables.get(selector.get(0));
        if (nodeMap == null) {
            return null;
        }
        DifyVariable variable = nodeMap.get(selector.get(1));
        if (variable == null) {
            return null;
        }
        if (selector.size() == 2) {
            return variable.segment();
        }
        JsonNode current = variable.segment().value();
        for (int i = 2; i < selector.size(); i++) {
            String part = selector.get(i);
            if (current == null || current.isNull()) {
                return null;
            }
            if (current.isObject()) {
                current = current.get(part);
            } else if (current.isArray() && part.matches("\\d+")) {
                current = current.get(Integer.parseInt(part));
            } else {
                return null;
            }
        }
        if (current == null || current.isNull()) {
            return null;
        }
        return DifySegment.of(current);
    }

    public DifySegment get(String selector) {
        return get(splitSelector(selector));
    }

    public void remove(List<String> selector) {
        if (selector == null || selector.isEmpty()) {
            return;
        }
        if (selector.size() == 1) {
            variables.remove(selector.get(0));
            return;
        }
        Map<String, DifyVariable> nodeMap = variables.get(selector.get(0));
        if (nodeMap != null) {
            nodeMap.remove(selector.get(1));
        }
    }

    /** 返回某节点前缀下的全部变量值副本。 */
    public Map<String, JsonNode> getByPrefix(String prefix) {
        Map<String, DifyVariable> nodeMap = variables.get(prefix);
        Map<String, JsonNode> result = new LinkedHashMap<>();
        if (nodeMap == null) {
            return result;
        }
        // 修改人:祝奔；时间：2026-12-17T05:08:30.990Z；修改原因/内容：整组读取同样纳入入参采集，避免 start/iteration 节点丢失入参；代码来源：AI生成
        nodeMap.keySet().forEach(name -> recordRead(List.of(prefix, name)));
        nodeMap.forEach((key, value) -> result.put(key, value.segment().value().deepCopy()));
        return result;
    }

    // 修改人:祝奔；时间：2026-12-24T06:16:05.664Z；修改原因/内容：从图节点建立标题到 id 索引，供提示词按标题引用变量回退解析；代码来源：AI生成
    /** 建立节点标题到节点 id 的只读索引（仅作用于模板按标题回退解析，不影响按 id 的变量读写）。 */
    public void indexNodeTitles(JsonNode graph) {
        if (graph == null || !graph.path("nodes").isArray()) {
            return;
        }
        for (JsonNode node : graph.path("nodes")) {
            String id = node.path("id").asText("");
            String title = node.path("data").path("title").asText("");
            if (!id.isBlank() && !title.isBlank()) {
                titleToNodeId.putIfAbsent(title, id);
            }
        }
    }

    /**
     * 渲染模板。未解析的变量保留原始 {@code {{#...#}}} 文本（与 Dify 行为一致），
     * 同时把缺失的 selector 以点分形式写入 missingSelectors，供节点级诊断使用。
     */
    public String renderTemplate(String template, List<String> missingSelectors) {
        return renderTemplateInternal(template, missingSelectors, false);
    }

    public String renderTemplate(String template) {
        return renderTemplate(template, null);
    }

    // 修改人:祝奔；时间：2026-12-24T06:16:05.664Z；修改原因/内容：新增按节点标题回退解析的渲染入口，仅供 LLM 提示词调用；代码来源：AI生成
    /** 渲染模板，按 nodeId 无法命中时回退按节点标题匹配首段，供 LLM 提示词插入变量使用。 */
    public String renderTemplateWithTitleFallback(String template, List<String> missingSelectors) {
        return renderTemplateInternal(template, missingSelectors, true);
    }

    public String renderTemplateWithTitleFallback(String template) {
        return renderTemplateWithTitleFallback(template, null);
    }

    // 修改人:祝奔；时间：2026-12-24T06:32:42.085Z；修改原因/内容：按遮蔽快照渲染模板，供运行详情展示提示词时避免泄露 secret 变量；代码来源：AI生成
    /** 使用遮蔽后的快照渲染模板（secret 显示为 ***），供运行详情对外展示，不影响真实执行。 */
    public String renderTemplateMasked(String template, boolean titleFallback) {
        if (template == null || template.isEmpty()) {
            return "";
        }
        ObjectNode maskedSnapshot = snapshot();
        DifyVariablePool masked = new DifyVariablePool(objectMapper);
        maskedSnapshot.fields().forEachRemaining(entry -> {
            JsonNode group = entry.getValue();
            if (group.isObject()) {
                group.fields().forEachRemaining(var ->
                        masked.add(List.of(entry.getKey(), var.getKey()), var.getValue()));
            }
        });
        masked.titleToNodeId.putAll(titleToNodeId);
        return titleFallback
                ? masked.renderTemplateWithTitleFallback(template)
                : masked.renderTemplate(template);
    }

    private String renderTemplateInternal(String template, List<String> missingSelectors, boolean titleFallback) {
        if (template == null) {
            return "";
        }
        // 修改人:祝奔；时间：2026-12-24T06:16:05.664Z；修改原因/内容：仅 LLM 回退渲染使用宽松 selector 模式以支持中文节点标题；代码来源：AI生成
        Matcher matcher = (titleFallback ? TITLE_FALLBACK_SELECTOR_PATTERN : SELECTOR_PATTERN).matcher(template);
        StringBuilder result = new StringBuilder();
        int cursor = 0;
        while (matcher.find()) {
            result.append(template, cursor, matcher.start());
            String fullMatch = matcher.group();
            String inner = matcher.group(1);
            List<String> selector = splitSelector(inner.substring(1, inner.length() - 1));
            boolean directLookup = !titleFallback || variables.containsKey(selector.get(0));
            // 修改人:祝奔；时间：2026-12-24T06:16:05.664Z；修改原因/内容：优先按原 selector 读取，仅当首段不是已存在的节点 id 分组时按标题回退到真实节点 id；代码来源：AI生成
            DifySegment segment = directLookup ? get(selector) : null;
            if (segment == null && !directLookup) {
                String nodeId = titleToNodeId.get(selector.get(0));
                if (nodeId != null) {
                    List<String> byId = new ArrayList<>(selector);
                    byId.set(0, nodeId);
                    segment = get(byId);
                }
            }
            if (segment == null) {
                if (missingSelectors != null) {
                    missingSelectors.add(String.join(".", selector));
                }
                result.append(fullMatch);
            } else {
                result.append(segment.text());
            }
            cursor = matcher.end();
        }
        result.append(template.substring(cursor));
        return result.toString();
    }

    /** 从模板中提取全部 selector（点分路径列表）。 */
    public static List<List<String>> extractSelectors(String template) {
        List<List<String>> selectors = new ArrayList<>();
        if (template == null) {
            return selectors;
        }
        Matcher matcher = SELECTOR_PATTERN.matcher(template);
        while (matcher.find()) {
            String inner = matcher.group(1);
            selectors.add(splitSelector(inner.substring(1, inner.length() - 1)));
        }
        return selectors;
    }

    /** 从归一化图的 features/environment/conversation 定义与运行输入构建变量池。 */
    public static DifyVariablePool fromGraph(JsonNode normalizedRoot,
                                             Map<String, Object> systemInputs,
                                             ObjectMapper objectMapper) {
        DifyVariablePool pool = new DifyVariablePool(objectMapper);
        JsonNode workflow = normalizedRoot.path("workflow");
        for (JsonNode variable : workflow.path("environment_variables")) {
            String name = variable.path("name").asText("");
            if (!name.isBlank()) {
                JsonNode value = variable.path("value");
                pool.add(List.of(ENV, name), value,
                        variable.path("secret").asBoolean(false));
            }
        }
        for (JsonNode variable : workflow.path("conversation_variables")) {
            String name = variable.path("name").asText("");
            if (!name.isBlank()) {
                pool.add(List.of(CONVERSATION, name), variable.path("value"), false);
            }
        }
        // 修改人:祝奔；时间：2026-12-24T06:16:05.664Z；修改原因/内容：构建变量池时同步建立节点标题索引；代码来源：AI生成
        pool.indexNodeTitles(normalizedRoot.path("workflow").path("graph"));
        if (systemInputs != null) {
            systemInputs.forEach((key, value) -> pool.add(List.of(SYSTEM, key), value));
        }
        return pool;
    }

    private void add(List<String> selector, JsonNode value, DifySegmentType type) {
        if (selector == null || selector.size() != 2) {
            throw new IllegalArgumentException("selector 必须恰好包含 [node_id, name] 两级");
        }
        JsonNode stored = value == null ? NullNode.getInstance() : value;
        variables.computeIfAbsent(selector.get(0), key -> new ConcurrentHashMap<>())
                .put(selector.get(1), new DifyVariable(List.copyOf(selector), DifySegment.of(stored, type)));
    }

    private void add(List<String> selector, JsonNode value, boolean secret) {
        if (selector == null || selector.size() != 2) {
            throw new IllegalArgumentException("selector 必须恰好包含 [node_id, name] 两级");
        }
        JsonNode stored = value == null ? NullNode.getInstance() : value;
        DifySegment segment = secret
                ? DifySegment.of(stored, DifySegmentType.SECRET)
                : DifySegment.of(stored);
        variables.computeIfAbsent(selector.get(0), key -> new ConcurrentHashMap<>())
                .put(selector.get(1), new DifyVariable(List.copyOf(selector), segment));
    }

    private static List<String> splitSelector(String selector) {
        return Arrays.stream(selector.split("\\.")).toList();
    }
}
