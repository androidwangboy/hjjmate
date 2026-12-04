package vip.mate.agent.context;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import vip.mate.agent.graph.executor.ToolResultStorage;
import vip.mate.agent.graph.guard.ToolLoopGuard;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段二 A 主线——新增解析器，从 provider 可见历史反推“skill 正文仍可见”，替代 graph state 作为“已加载”事实源；代码来源：AI生成
/**
 * 从 provider 可见历史反推“哪些 skill 的 SKILL.md 正文仍在上下文中”。
 *
 * <p>graph state 的 {@code loadedSkills} 只证明本 run 发起过 {@code load_skill} 调用，
 * 压缩把 ToolResponse 摘要掉后这个集合不会自动失效，导致系统一方面告诉模型
 * “已加载、不要重读”，另一方面模型根本看不到正文。本类以“可见历史中存在一次
 * 成功的 load_skill 调用且其响应体仍完整”为判据，供各处一致性消费点使用。
 *
 * <p>判据刻意不依赖精确的占位符枚举：任何被压缩管线改写过的响应体都会带上
 * 这些标记之一；未命中标记的视为正文仍可见。spill marker 虽带 path 可恢复，
 * 但正文已不在上下文，故同样视为不可见——这会给模型一次重载机会，符合预期。
 */
public final class LoadedSkillHistoryResolver {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String LOAD_SKILL_TOOL = "load_skill";

    // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段二 A 主线——压缩边界显式列出被驱逐的 skill，供解析器排除“state 仍记录但正文已不可见”的假阳性；代码来源：AI生成
    /** 压缩边界写入可见历史的 eviction marker；与 ReasoningNode 的 hint marker 区分，避免 PTL 重算时误删。 */
    public static final String EVICTED_MARKER_PREFIX = "[skill-visibility-evicted] ";

    /** 压缩管线改写响应体时留下的标记；命中任意一个即认为正文已不可见。 */
    private static final String[] CLEARED_MARKERS = {
            "[Old tool output cleared",              // buildAgedPlaceholder
            "cleared to save context",               // buildInformativeCleared
            "[旧工具输出已清理以节省上下文空间]",     // prePruneForSummary
            "duplicate tool output omitted",         // dedup
            "was already loaded earlier in this run",// 同批重复 load_skill 的合成响应
            ToolResultStorage.SPILL_MARKER_PREFIX    // spill preview（正文已落盘，不在上下文）
    };

    private LoadedSkillHistoryResolver() {
    }

    /**
     * 返回候选集合中可以确认“正文仍可见”的 skill 名字（保留原始大小写）。
     *
     * @param visibleMessages 即将发给模型的消息列表（已预算裁剪、已压缩）
     * @param candidates      graph state 中记录的已加载 skill 名字
     */
    public static Set<String> resolveVisible(List<Message> visibleMessages, Set<String> candidates) {
        if (candidates == null || candidates.isEmpty() || visibleMessages == null || visibleMessages.isEmpty()) {
            return Set.of();
        }

        // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段二 A 主线——先读取压缩边界 eviction marker，明确排除正文已被摘要驱逐的 skill；代码来源：AI生成
        Set<String> evicted = parseEvictedSkills(visibleMessages);

        // 1. 收集候选的 load_skill 调用：callId -> skillName
        Map<String, String> callIdToSkill = new LinkedHashMap<>();
        for (Message message : visibleMessages) {
            if (!(message instanceof AssistantMessage assistant) || assistant.getToolCalls() == null) {
                continue;
            }
            for (AssistantMessage.ToolCall call : assistant.getToolCalls()) {
                if (call == null || !LOAD_SKILL_TOOL.equals(call.name())) {
                    continue;
                }
                String skill = parseSkillName(call.arguments());
                if (skill == null || !containsIgnoreCase(candidates, skill)
                        || containsIgnoreCase(evicted, skill)) {
                    continue;
                }
                callIdToSkill.put(call.id(), skill);
            }
        }
        if (callIdToSkill.isEmpty()) {
            return Set.of();
        }

        // 2. 只看仍留在可见历史里、且未被压缩改写的 ToolResponse
        Set<String> visible = new LinkedHashSet<>();
        for (Message message : visibleMessages) {
            if (!(message instanceof ToolResponseMessage responses) || responses.getResponses() == null) {
                continue;
            }
            for (ToolResponseMessage.ToolResponse response : responses.getResponses()) {
                String skill = callIdToSkill.get(response.id());
                // 修改人:祝奔；时间：2026-12-03T08:27:03.803Z；修改原因/内容：JDK 21 聚焦测试修复——去重条件写反导致首次真实响应被跳过；只跳过已收录的 skill；代码来源：AI生成
                if (skill == null || visible.contains(skill)) {
                    continue;
                }
                String body = response.responseData();
                if (body == null || body.isBlank() || isCleared(body)) {
                    continue;
                }
                visible.add(skill);
            }
        }
        return Collections.unmodifiableSet(visible);
    }

    /** 是否存在成功的、正文仍可见的 load_skill 调用。 */
    public static boolean hasVisibleLoad(List<Message> visibleMessages, String skillName) {
        if (skillName == null || skillName.isBlank()) {
            return false;
        }
        return resolveVisible(visibleMessages, Set.of(skillName)).contains(skillName);
    }

    /**
     * 提取消息列表中发起过 load_skill 的名字，供压缩边界记录“哪些正文被驱逐”。
     * 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段二 A 主线——压缩前/后对比可见正文需要稳定的 skill 名集合；代码来源：AI生成
     */
    public static Set<String> extractRequestedSkillNames(List<Message> messages) {
        Set<String> names = new LinkedHashSet<>();
        if (messages == null || messages.isEmpty()) {
            return names;
        }
        for (Message message : messages) {
            if (!(message instanceof AssistantMessage assistant) || assistant.getToolCalls() == null) {
                continue;
            }
            for (AssistantMessage.ToolCall call : assistant.getToolCalls()) {
                if (call == null || !LOAD_SKILL_TOOL.equals(call.name())) {
                    continue;
                }
                String skill = parseSkillName(call.arguments());
                if (skill != null) {
                    names.add(skill);
                }
            }
        }
        return names;
    }

    /** 解析压缩边界写入历史的 eviction marker 中的反引号 skill 名。 */
    private static Set<String> parseEvictedSkills(List<Message> messages) {
        Set<String> evicted = new LinkedHashSet<>();
        if (messages == null || messages.isEmpty()) {
            return evicted;
        }
        for (Message message : messages) {
            // 修改人:祝奔；时间：2026-12-03T08:27:03.803Z；修改原因/内容：JDK 21 编译修复——SystemMessage 使用 Message.getText() 读取正文；代码来源：AI生成
            if (!(message instanceof SystemMessage sm) || sm.getText() == null
                    || !sm.getText().startsWith(EVICTED_MARKER_PREFIX)) {
                continue;
            }
            // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段二 A 主线——解析 eviction marker 的反引号名称；代码来源：AI生成
            String[] parts = sm.getText().split("`");
            for (int i = 1; i < parts.length; i += 2) {
                String skill = parts[i].trim();
                if (!skill.isEmpty()) {
                    evicted.add(skill);
                }
            }
        }
        return evicted;
    }

    private static boolean isCleared(String body) {
        if (body == null) {
            return true;
        }
        for (String marker : CLEARED_MARKERS) {
            if (body.contains(marker)) {
                return true;
            }
        }
        // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段二 A 主线——失败/被拒/重复 load_skill 响应不能算“正文可见”；代码来源：AI生成
        String lower = body.toLowerCase(Locale.ROOT);
        return ToolLoopGuard.isFailure(body)
                || (lower.contains("not found") && lower.contains("skill"))
                || lower.contains("not allowed")
                || lower.contains("not enabled")
                || lower.contains("not available for this agent");
    }

    private static boolean containsIgnoreCase(Set<String> candidates, String name) {
        for (String candidate : candidates) {
            if (candidate != null && candidate.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    private static String parseSkillName(String arguments) {
        if (arguments == null || arguments.isBlank()) {
            return null;
        }
        try {
            JsonNode node = OBJECT_MAPPER.readTree(arguments);
            for (String key : new String[]{"skillName", "skill_name", "name"}) {
                JsonNode value = node.get(key);
                if (value != null && !value.isNull() && !value.asText().isBlank()) {
                    return value.asText().trim();
                }
            }
        } catch (Exception ignored) {
            // 非法参数不参与判据
        }
        return null;
    }

    /** 供日志/诊断使用：归一化 skill 名（与实际门控一致的大小写策略）。 */
    static String normalize(String name) {
        return name == null ? null : name.trim().toLowerCase(Locale.ROOT);
    }
}
