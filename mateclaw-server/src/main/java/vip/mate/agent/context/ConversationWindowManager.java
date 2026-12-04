package vip.mate.agent.context;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallback;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import org.springframework.stereotype.Component;
import vip.mate.agent.graph.executor.ToolResultStorage;
import vip.mate.agent.prompt.PromptLoader;
import vip.mate.config.ConversationWindowProperties;
import vip.mate.memory.spi.MemoryManager;
import vip.mate.workspace.conversation.ConversationService;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 会话历史上下文窗口管理器（四阶段压缩升级版）
 * <p>
 * 四阶段压缩策略：
 * <ol>
 *   <li>Soft Trim — 裁剪旧工具结果为 head+tail</li>
 *   <li>Hard Clear — 替换所有旧工具结果为占位符</li>
 *   <li>Pre-Prune — 喂给摘要 LLM 前清理工具输出（减少摘要输入 token）</li>
 *   <li>LLM 结构化摘要 — Goal/Progress/Decisions/Files/NextSteps 模板，支持迭代更新</li>
 * </ol>
 * <p>
 * 关键特性：
 * <ul>
 *   <li>迭代摘要更新：多轮压缩时将旧摘要 + 新轮次合并，信息不丢失</li>
 *   <li>动态 Token 预算：基于模型上下文长度计算尾部保护和摘要预算</li>
 *   <li>压缩冷却机制：摘要失败后 10 分钟内不重试，防止雪崩</li>
 *   <li>MemoryProvider 钩子：压缩前通知记忆 provider 提取关键信息</li>
 * </ul>
 * <p>
 * 安全设计：摘要内容作为 UserMessage 注入（非 SystemMessage），
 * 避免历史用户输入被提升为系统级指令。
 *
 * @author MateClaw Team
 */
@Slf4j
@Component
// 修改人:祝奔；时间：2026-12-03T09:41:38.851Z；修改原因/内容：启动修复——只保留单一构造器供 Spring 注入，可选依赖继续走 setter；代码来源：AI生成
@RequiredArgsConstructor
public class ConversationWindowManager {

    // ==================== Prompt 模板 ====================

    /** 首次压缩：结构化摘要系统提示 */
    private static final String STRUCTURED_SUMMARY_SYSTEM = PromptLoader.loadPrompt("context/structured-summary-system");
    /** 首次压缩：用户提示模板 */
    private static final String STRUCTURED_SUMMARY_USER = PromptLoader.loadPrompt("context/structured-summary-user");
    /** 迭代更新：合并旧摘要 + 新轮次 */
    private static final String STRUCTURED_SUMMARY_UPDATE = PromptLoader.loadPrompt("context/structured-summary-update");

    /** 摘要注入前缀 (package-private for test assertions) */
    static final String SUMMARY_PREFIX =
            "[上下文压缩] 更早的对话轮次已被压缩为摘要以节省上下文空间。" +
            "以下摘要描述了已完成的工作，当前会话状态可能已反映这些变更。" +
            "请基于摘要和当前状态继续，避免重复已完成的工作：\n\n";

    /**
     * Marker prefix used by the first-user anchor. Lets compaction skip
     * previously-injected anchors when looking for the "real" first user
     * message in a subsequent round.
     *
     * <p>Package-private so unit tests can assert on the marker.
     */
    static final String ANCHOR_PREFIX = "[Original goal]\n";

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：新增工具正文指纹函数，用于内存友好的重复输出检测；代码来源：AI生成
    private static long outputFingerprint(String body) {
        return (((long) body.hashCode()) << 32) ^ (body.length() & 0xffffffffL);
    }

    // ==================== 序列化截断参数 ====================

    private static final int CONTENT_MAX = 6000;
    private static final int CONTENT_HEAD = 4000;
    private static final int CONTENT_TAIL = 1500;

    /**
     * Minimum body size at which the duplicate-output placeholder is preferred
     * over keeping the verbatim copy. Below this size the placeholder text
     * (~80 chars) is comparable to the body itself, so deduplication only
     * complicates the prompt without saving meaningful tokens. Above this
     * size the dedup placeholder is a real win.
     */
    private static final int DEDUP_MIN_CHARS = 500;

    // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段三 C——skill 正文只在 pin 预算内免压缩，超出预算改走 spill；代码来源：AI生成
    private static final String LOAD_SKILL_TOOL = "load_skill";
    private static final int DEFAULT_SKILL_PIN_MAX_COUNT = 3;
    private static final int DEFAULT_SKILL_PIN_MAX_CHARS = 24_000;

    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：新增摘要收缩下限，避免最终钳制先丢最新尾部而完整保留冗长摘要；代码来源：AI生成
    /** Floor kept when shrinking a summary artifact before touching the recent tail. */
    private static final int MIN_ARTIFACT_KEEP_TOKENS = 160;

    /**
     * Tool names whose results must never be compacted into a one-line
     * summary.
     *
     * <p>Sub-agent delegations are irreplaceable: the child runs an
     * independent LLM session that the parent cannot reproduce, so dropping
     * earlier batches forces the parent to re-dispatch the same children to
     * recover what was lost.
     *
     * <p>{@code load_skill} returns the SKILL.md content at load time —
     * a snapshot of the skill's constraints, flow, and script entrypoints.
     * Up to {@link ConversationWindowProperties#getSkillPinMaxCount()} /
     * {@link ConversationWindowProperties#getSkillPinMaxChars()} of that
     * snapshot is pinned verbatim. Bodies outside the pin budget are spilled
     * to disk with a recoverable path and a re-load hint instead of being
     * silently cleared — an unbounded pin let one 50KB+ skill defeat every
     * compaction phase.
     *
     * <p>Every other tool (read_file, shell, search, memory) can be
     * re-invoked cheaply if the parent decides it needs the data again.
     */
    private static final java.util.Set<String> PRUNE_EXEMPT_TOOLS = java.util.Set.of(
            "delegateToAgent",
            "delegateParallel",
            "load_skill"
    );

    // ==================== 冷却机制 ====================

    /** 摘要失败后的冷却时间（毫秒）：10 分钟 */
    private static final long SUMMARY_COOLDOWN_MS = 600_000;

    // ==================== 依赖 ====================

    private final ConversationWindowProperties properties;
    private final MemoryManager memoryManager;
    private final ConversationService conversationService;

    /**
     * Optional — adaptive compaction trigger for small context windows.
     * Setter-injected so the many direct test constructions keep the plain
     * configured ratio (null → previous behavior).
     */
    private PrefixBudgetPlanner prefixBudgetPlanner;

    @Autowired(required = false)
    public void setPrefixBudgetPlanner(PrefixBudgetPlanner prefixBudgetPlanner) {
        this.prefixBudgetPlanner = prefixBudgetPlanner;
    }

    /**
     * Optional spill store, injected via setter so unit tests and the two
     * existing 3-arg constructor callers in tests stay source-compatible.
     * When {@code null}, prune falls back to "keep originals verbatim" — no
     * lossy summary rewrite is ever applied. Spring autowires this when
     * {@link ToolResultStorage} is on the context.
     */
    private ToolResultStorage toolResultStorage;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setToolResultStorage(ToolResultStorage toolResultStorage) {
        this.toolResultStorage = toolResultStorage;
    }

    /**
     * Optional stream tracker for broadcasting {@code compact_status}
     * SSE events. Wired via setter so unit tests can leave it {@code null}
     * without dragging in the channel layer. When present, every
     * compaction emits start/skipped/summarize/done events so the
     * frontend can render a boundary card and a status line in real
     * time.
     */
    private vip.mate.channel.web.ChatStreamTracker streamTracker;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setStreamTracker(vip.mate.channel.web.ChatStreamTracker streamTracker) {
        this.streamTracker = streamTracker;
    }

    // ==================== 状态 ====================

    /** 摘要缓存：key = "conversationId:oldMessageCount" */
    private final ConcurrentHashMap<String, CachedSummary> summaryCache = new ConcurrentHashMap<>();
    private static final long CACHE_TTL_MS = 30 * 60 * 1000L;

    /** 迭代摘要：上一次压缩生成的摘要文本（per conversation） */
    private final ConcurrentHashMap<String, String> previousSummaries = new ConcurrentHashMap<>();

    /** 每个会话的压缩次数 */
    private final ConcurrentHashMap<String, Integer> compressionCounts = new ConcurrentHashMap<>();

    /** 每个会话的摘要冷却截止时间 */
    private final ConcurrentHashMap<String, Long> summaryCooldownUntil = new ConcurrentHashMap<>();

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：新增摘要状态访问时间与生成锁，修复状态无界增长和同会话重复调用摘要 LLM；代码来源：AI生成
    /** Last time any summary-related state was touched, used for bounded eviction. */
    private final ConcurrentHashMap<String, Long> summaryStateTouchedAt = new ConcurrentHashMap<>();
    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：per-conversation 锁改为固定条带，避免 TTL 清理删除锁后同会话并发调用摘要 LLM；代码来源：AI生成
    /** Fixed-size lock stripes — never evicted, so a held lock can't be replaced mid-compaction. */
    private static final int SUMMARY_LOCK_STRIPES = 64;
    private final Object[] summaryLockStripes = buildSummaryLockStripes();
    /** Even when TTL has not elapsed, cap the number of retained conversation states. */
    private static final int MAX_SUMMARY_STATE_CONVERSATIONS = 512;

    private static Object[] buildSummaryLockStripes() {
        Object[] stripes = new Object[SUMMARY_LOCK_STRIPES];
        for (int i = 0; i < stripes.length; i++) {
            stripes[i] = new Object();
        }
        return stripes;
    }

    private Object summaryLockFor(String conversationId) {
        int hash = conversationId == null ? 0 : conversationId.hashCode();
        return summaryLockStripes[(hash & Integer.MAX_VALUE) % SUMMARY_LOCK_STRIPES];
    }

    private void touchSummaryState(String conversationId) {
        if (conversationId != null && !conversationId.isEmpty()) {
            summaryStateTouchedAt.put(conversationId, System.currentTimeMillis());
        }
    }

    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：抽取统一的会话状态移除逻辑，供 TTL 与容量上限清理共用；代码来源：AI生成
    private void removeSummaryState(String conversationId) {
        previousSummaries.remove(conversationId);
        compressionCounts.remove(conversationId);
        summaryCooldownUntil.remove(conversationId);
        summaryCache.keySet().removeIf(key -> key.startsWith(conversationId + ":"));
        summaryStateTouchedAt.remove(conversationId);
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：缓存键改为包可见以便回归测试直接断言内容指纹去重；代码来源：AI生成
    static String summaryCacheKey(String conversationId, List<Message> oldMessages, int round) {
        if (oldMessages.isEmpty()) {
            return conversationId + ":0";
        }
        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：缓存键加入全部消息的内容指纹，避免首尾相同但中间不同的批次误命中旧摘要；代码来源：AI生成
        int contentHash = 1;
        for (Message message : oldMessages) {
            contentHash = 31 * contentHash + extractSummaryText(message).hashCode();
        }
        String first = extractSummaryText(oldMessages.get(0));
        String last = extractSummaryText(oldMessages.get(oldMessages.size() - 1));
        return conversationId + ":" + oldMessages.size() + ":" + round
                + ":" + Integer.toHexString(contentHash)
                + ":" + Integer.toHexString(first.hashCode())
                + ":" + Integer.toHexString(last.hashCode());
    }

    /** Per-conversation last-PTL-forced-compaction timestamp. The structured
     *  PTL retry path is guarded by {@link #PTL_FORCE_LLM_COOLDOWN_MS} — a
     *  second PTL hit within the cooldown falls straight back to tail-only
     *  trimming. Without this, a model that keeps regenerating tool-call
     *  loops can drive a chain of summary-LLM calls and lock the
     *  conversation in a compaction storm. */
    private final ConcurrentHashMap<String, Long> ptlForceCompactAt = new ConcurrentHashMap<>();

    /**
     * Default max input tokens for the configured model window. Surfaced for
     * the per-loop budgeter so the L1 (multi-turn compaction) and L2
     * (per-iteration trim) layers stay calibrated to the same number.
     */
    public int getDefaultMaxInputTokens() {
        return properties != null ? properties.getDefaultMaxInputTokens() : 0;
    }

    /** Cooldown window after a structured PTL compaction during which a
     *  follow-up PTL is downgraded to tail-only. Picked so a single ReAct
     *  loop that retries within seconds can't burn another summary LLM
     *  call, while still letting the next real conversation turn (minutes
     *  later) get a fresh structured pass. */
    private static final long PTL_FORCE_LLM_COOLDOWN_MS = 60_000L;

    // ==================== 主入口 ====================

    /**
     * 将会话历史裁剪到上下文窗口内。
     *
     * @param messages          已转换的 Spring AI 消息列表（不含当前用户消息）
     * @param systemPrompt      系统提示词文本
     * @param currentUserMessage 当前用户输入（纳入窗口预算计算，但不拼入返回结果）
     * @param maxInputTokens    模型最大输入 token（0 或 null 使用全局默认）
     * @param chatModel         用于生成摘要的 ChatModel
     * @param conversationId    会话 ID（用于缓存和迭代摘要）
     * @param agentId           Agent ID（用于 MemoryProvider 钩子）
     * @return 裁剪后的消息列表
     */
    public List<Message> fitToWindow(List<Message> messages, String systemPrompt,
                                     String currentUserMessage,
                                     Integer maxInputTokens, ChatModel chatModel,
                                     String conversationId, Long agentId) {
        return fitToWindow(messages, systemPrompt, currentUserMessage,
                maxInputTokens, chatModel, conversationId, agentId, null, null);
    }

    /**
     * Same as the 7-arg overload but additionally accounts for the tool
     * definitions sent on every LLM call. Without {@code toolCallbacks},
     * the budget calculation underestimates the actual request size by the
     * full size of the tools schema (often several thousand tokens for
     * agents bound to multiple MCP servers), making compression fire too
     * late and producing HTTP 400 once the request hits the model.
     */
    public List<Message> fitToWindow(List<Message> messages, String systemPrompt,
                                     String currentUserMessage,
                                     Integer maxInputTokens, ChatModel chatModel,
                                     String conversationId, Long agentId,
                                     java.util.Collection<ToolCallback> toolCallbacks) {
        return fitToWindow(messages, systemPrompt, currentUserMessage,
                maxInputTokens, chatModel, conversationId, agentId, toolCallbacks, null);
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：新增以最终 UserMessage 为输入的重载，把图片附件等媒体 token 计入固定前缀；代码来源：AI生成
    /**
     * Budget-aware overload used by the agent initial-state builders. The
     * message passed here is the exact one that will be appended after
     * compaction, so media attachments and routing-derived text are charged
     * to the fixed prefix instead of being silently dropped from the budget.
     */
    public List<Message> fitToWindow(List<Message> messages, String systemPrompt,
                                     UserMessage currentUser,
                                     Integer maxInputTokens, ChatModel chatModel,
                                     String conversationId, Long agentId,
                                     java.util.Collection<ToolCallback> toolCallbacks,
                                     String workspaceBasePath) {
        return fitToWindowCore(messages, systemPrompt,
                currentUser == null ? "" : currentUser.getText(),
                maxInputTokens, chatModel, conversationId, agentId, toolCallbacks,
                workspaceBasePath, TokenEstimator.estimateMediaTokens(currentUser), new TokenCounts());
    }

    /**
     * Most comprehensive overload — adds {@code workspaceBasePath} so the
     * pre-pass that prunes old tool results can route oversized bodies to
     * the agent's workspace spill directory via {@link ToolResultStorage}.
     *
     * <p>When {@code workspaceBasePath} is {@code null}, spill files land in
     * the configured base dir, or the JVM tmpdir as last resort (see
     * {@link ToolResultStorage#resolveBaseDir(String)}). Workspace-aware
     * callers should always pass the path so historical spill files stay
     * grouped with the workspace that produced them.
     */
    public List<Message> fitToWindow(List<Message> messages, String systemPrompt,
                                     String currentUserMessage,
                                     Integer maxInputTokens, ChatModel chatModel,
                                     String conversationId, Long agentId,
                                     java.util.Collection<ToolCallback> toolCallbacks,
                                     String workspaceBasePath) {
        return fitToWindowCore(messages, systemPrompt, currentUserMessage,
                maxInputTokens, chatModel, conversationId, agentId, toolCallbacks,
                workspaceBasePath, 0, new TokenCounts());
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：统一核心入口，承接媒体 token 与本次调用内的 token 估算缓存；代码来源：AI生成
    private List<Message> fitToWindowCore(List<Message> messages, String systemPrompt,
                                          String currentUserMessage,
                                          Integer maxInputTokens, ChatModel chatModel,
                                          String conversationId, Long agentId,
                                          java.util.Collection<ToolCallback> toolCallbacks,
                                          String workspaceBasePath,
                                          int currentExtraTokens, TokenCounts counts) {
        int defaultMax = properties != null ? properties.getDefaultMaxInputTokens() : 0;
        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：conversationId 为 null 时统一归一化，避免 ConcurrentHashMap 键为 null 抛 NPE；代码来源：AI生成
        String convId = normalizeConversationId(conversationId);
        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：TTL 清理改为每次窗口适配都执行，避免压缩过一次的会话状态永久驻留；代码来源：AI生成
        evictExpiredEntries();

        int effectiveMax = (maxInputTokens != null && maxInputTokens > 0) ? maxInputTokens : defaultMax;
        // Small windows compact later (higher trigger ratio): summarizing at
        // 75% of an 8k window throws away room it cannot afford to lose.
        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：配置对象允许为 null（测试直接构造），读取触发比时补默认值；代码来源：AI生成
        double configuredRatio = properties != null ? properties.getCompactTriggerRatio() : 0.75;
        double triggerRatio = prefixBudgetPlanner != null
                ? prefixBudgetPlanner.compactTriggerRatioFor(effectiveMax, configuredRatio)
                : configuredRatio;
        int triggerThreshold = (int) (effectiveMax * triggerRatio);

        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：system/current 统一按“消息”口径计费并纳入媒体 token，历史估算走本次调用的缓存；代码来源：AI生成
        int systemTokens = TokenEstimator.estimateTokens(systemPrompt) + TokenEstimator.PER_MESSAGE_OVERHEAD;
        int currentMsgTokens = TokenEstimator.estimateTokens(currentUserMessage)
                + TokenEstimator.PER_MESSAGE_OVERHEAD + currentExtraTokens;
        int toolsTokens = TokenEstimator.estimateToolsTokens(toolCallbacks);
        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：把运行时注入的不可裁剪前缀（RuntimeContext/wiki/技能目录/进度账本等）计入固定前缀，修复预算低估；代码来源：AI生成
        int prefixReserveTokens = estimateRuntimePrefixReserveTokens(effectiveMax, systemTokens, toolsTokens);

        if (messages == null || messages.isEmpty()) {
            // Still surface an occupancy snapshot for the very first turn so
            // the chat panel shows context usage from message one on.
            int firstTurnTotal = systemTokens + currentMsgTokens + toolsTokens + prefixReserveTokens;
            broadcastContextUsage(convId, effectiveMax, systemTokens, currentMsgTokens,
                    0, toolsTokens, prefixReserveTokens, false);
            // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：首轮固定前缀自身超窗时没有历史可压，显式发出诊断事件并统一返回空列表；代码来源：AI生成
            if (effectiveMax > 0 && firstTurnTotal > effectiveMax) {
                log.warn("[ConversationWindow] First turn fixed prefix {} exceeds window {} (system={}, current={}, tools={}, reserve={}), conv={}",
                        firstTurnTotal, effectiveMax, systemTokens, currentMsgTokens, toolsTokens,
                        prefixReserveTokens, convId);
                broadcastCompactStatus(convId, "skipped", Map.of(
                        "reason", "first_turn_overflow",
                        "window", effectiveMax,
                        "fixedTokens", firstTurnTotal));
            }
            return messages == null ? List.of() : messages;
        }

        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：窗口未知（0/未配置）时不能再按 0 预算清空全部历史，改为原样返回；代码来源：AI生成
        if (effectiveMax <= 0) {
            log.warn("[ConversationWindow] Effective window unknown (maxInputTokens={}, default={}); skipping window fit, conv={}",
                    maxInputTokens, defaultMax, convId);
            return messages;
        }

        long spillsAtEntry = (toolResultStorage != null) ? toolResultStorage.getSpillCount() : 0L;

        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：先按原始正文判断阈值，只有确实需要压缩时才做落盘/去重预裁剪，避免短会话产生无谓副作用；代码来源：AI生成
        int rawHistoryTokens = counts.of(messages);
        int rawTotalTokens = systemTokens + currentMsgTokens + rawHistoryTokens + toolsTokens + prefixReserveTokens;
        if (rawTotalTokens <= triggerThreshold) {
            // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：低于阈值时仍广播一次 usage，保持首轮与后续轮次的 UI 行为一致；代码来源：AI生成
            broadcastContextUsage(convId, effectiveMax, systemTokens, currentMsgTokens,
                    rawHistoryTokens, toolsTokens, prefixReserveTokens, false);
            return messages;
        }

        messages = pruneOldToolResultsForModelInput(messages, convId, workspaceBasePath);
        int historyTokens = counts.of(messages);
        int totalTokens = systemTokens + currentMsgTokens + historyTokens + toolsTokens + prefixReserveTokens;

        log.info("[ConversationWindow] 超阈值: {} tokens (system={}, current={}, history={}, tools={}, reserve={}) > {} 触发阈值 (max={}), conv={}",
                totalTokens, systemTokens, currentMsgTokens, historyTokens, toolsTokens, prefixReserveTokens,
                triggerThreshold, effectiveMax, convId);

        if (totalTokens <= triggerThreshold) {
            broadcastContextUsage(convId, effectiveMax, systemTokens, currentMsgTokens,
                    historyTokens, toolsTokens, prefixReserveTokens, false);
            return messages;
        }
        broadcastContextUsage(convId, effectiveMax, systemTokens, currentMsgTokens,
                historyTokens, toolsTokens, prefixReserveTokens, true);

        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：预算目标改用独立的压缩后占比，安全余量按窗口自适应，避免压缩后立刻再次触发；代码来源：AI生成
        int safetyReserve = computeSafetyReserve(effectiveMax);
        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：固定前缀纳入运行时预留，避免历史预算偏大；代码来源：AI生成
        int fixedTokens = systemTokens + currentMsgTokens + toolsTokens + prefixReserveTokens;
        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：压缩后目标占比低于触发阈值时才生效，高于阈值时显式告警并回退到阈值；代码来源：AI生成
        int targetWindow = effectivePostCompactionTargetWindow(effectiveMax, triggerThreshold);
        int historyBudget = computeHistoryBudget(targetWindow, fixedTokens, safetyReserve);
        log.info("[ConversationWindow] History budget: window={}, target={}, fixed={}, safety={}, historyBudget={}, conv={}",
                effectiveMax, targetWindow, fixedTokens, safetyReserve, historyBudget, convId);
        if (historyBudget <= 0) {
            // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：预算为 0 时直接丢弃历史，避免无谓的摘要 LLM 调用和仍然超窗的结果；代码来源：AI生成
            log.warn("[ConversationWindow] Fixed prefix ({}) + safety ({}) leaves no history budget in window {}; "
                            + "dropping all history and skipping summary LLM, conv={}",
                    fixedTokens, safetyReserve, effectiveMax, convId);
            broadcastCompactStatus(convId, "skipped", Map.of(
                    "reason", "no_history_budget",
                    "fixedTokens", fixedTokens,
                    "safetyReserve", safetyReserve,
                    "window", effectiveMax));
            broadcastContextUsage(convId, effectiveMax, systemTokens, currentMsgTokens,
                    0, toolsTokens, prefixReserveTokens, true);
            return List.of();
        }

        // 尾部保护 token 预算：阈值的 20%
        int tailTokenBudget = (int) (triggerThreshold * 0.20);

        List<Message> compacted = compactMessages(messages, historyBudget, tailTokenBudget, chatModel,
                convId, agentId, totalTokens, spillsAtEntry, "token_threshold",
                workspaceBasePath, counts);
        // Re-broadcast so the occupancy gauge falls immediately after
        // compaction instead of waiting for the next window-fit pass.
        // 修改人:祝奔；时间：2026-12-03T10:17:37.647Z；修改原因/内容：压缩后增加最终预算钳制并让 willCompact 反映真实溢出；代码来源：AI生成
        compacted = enforcePostCompactionBudget(compacted, historyBudget, convId, workspaceBasePath, counts);
        int compactedHistoryTokens = counts.of(compacted);
        int postTotalTokens = fixedTokens + compactedHistoryTokens;
        boolean stillOverWindow = postTotalTokens > effectiveMax;
        if (stillOverWindow) {
            log.warn("[ConversationWindow] Post-compaction still over window: total={} > window={}, fixed={}, history={}, conv={}",
                    postTotalTokens, effectiveMax, fixedTokens, compactedHistoryTokens, convId);
        }
        broadcastContextUsage(convId, effectiveMax, systemTokens, currentMsgTokens,
                              compactedHistoryTokens, toolsTokens, prefixReserveTokens, stillOverWindow);
        return compacted;
    }

    // 修改人:祝奔；时间：2026-12-03T10:17:37.647Z；修改原因/内容：历史预算按窗口剩余量计算并允许为 0，避免固定前缀过大时压缩目标仍不可能达标；代码来源：AI生成
    int computeHistoryBudget(int effectiveMax, int fixedTokens, int safetyReserve) {
        if (effectiveMax <= 0) {
            return 0;
        }
        int budget = effectiveMax - fixedTokens - Math.max(0, safetyReserve);
        return Math.max(0, budget);
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：安全余量按窗口自适应并夹在配置上下界之间；代码来源：AI生成
    int computeSafetyReserve(int effectiveMax) {
        if (properties == null || effectiveMax <= 0) {
            return 0;
        }
        int reserve = (int) (effectiveMax * properties.getSafetyReserveRatio());
        return Math.max(properties.getSafetyReserveMinTokens(),
                Math.min(reserve, properties.getSafetyReserveMaxTokens()));
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：压缩后目标窗口独立于触发阈值，确保压缩完成留有确定 headroom；代码来源：AI生成
    int postCompactionTargetWindow(int effectiveMax) {
        if (properties == null || effectiveMax <= 0) {
            return effectiveMax;
        }
        double ratio = properties.getPostCompactionTargetRatio();
        return (ratio > 0 && ratio <= 1) ? (int) (effectiveMax * ratio) : effectiveMax;
    }

    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：新增生效目标窗口计算，目标占比必须低于触发阈值，否则静默失效；代码来源：AI生成
    int effectivePostCompactionTargetWindow(int effectiveMax, int triggerThreshold) {
        if (effectiveMax <= 0) {
            return 0;
        }
        int configuredTarget = postCompactionTargetWindow(effectiveMax);
        if (configuredTarget >= effectiveMax) {
            return triggerThreshold;
        }
        if (configuredTarget >= triggerThreshold) {
            log.warn("[ConversationWindow] postCompactionTargetRatio target {} >= trigger {}; the configured ratio "
                            + "cannot take effect, falling back to trigger threshold",
                    configuredTarget, triggerThreshold);
            return triggerThreshold;
        }
        return configuredTarget;
    }

    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：新增运行时非历史前缀预留估算，供 L1 预算与 L2 循环预算共用同一口径；代码来源：AI生成
    /**
     * Estimate the tokens consumed by prompt blocks that are injected at
     * runtime and cannot be compacted away (RuntimeContext, wiki, skill
     * catalog, progress ledger, notifications). Kept bounded by config and
     * by {@link PrefixBudgetPlanner}'s injection budget when budgeting is on.
     */
    public int estimateRuntimePrefixReserveTokens(int effectiveMax, int systemTokens, int toolsTokens) {
        if (properties == null || effectiveMax <= 0) {
            return 0;
        }
        int ratioReserve = (int) (effectiveMax * Math.max(0d, properties.getNonHistoryPrefixReserveRatio()));
        int reserve = Math.max(properties.getNonHistoryPrefixReserveMinTokens(),
                Math.min(ratioReserve, properties.getNonHistoryPrefixReserveMaxTokens()));
        if (prefixBudgetPlanner == null) {
            return reserve;
        }
        try {
            PrefixBudgetPlan plan = prefixBudgetPlanner.plan(effectiveMax, systemTokens, toolsTokens);
            if (plan == null || !plan.enabled() || plan.injectionBudgetTokens() <= 0
                    || plan.injectionBudgetTokens() == Integer.MAX_VALUE) {
                return reserve;
            }
            return Math.min(reserve, plan.injectionBudgetTokens());
        } catch (Exception e) {
            log.debug("[ConversationWindow] prefix reserve estimate failed: {}", e.getMessage());
            return reserve;
        }
    }

    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：新增会话 ID 归一化，避免 null 键进入并发 Map；代码来源：AI生成
    private static String normalizeConversationId(String conversationId) {
        return (conversationId == null || conversationId.isBlank()) ? "anonymous" : conversationId;
    }

    /** Compaction-produced messages must survive deterministic clamping whenever possible. */
    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：识别摘要/锚点/技能驱逐标记，避免最终钳制先删掉刚生成的摘要；代码来源：AI生成
    private static boolean isCompactionArtifact(Message message) {
        if (message == null) {
            return false;
        }
        String text = message.getText();
        return text != null && (text.startsWith(SUMMARY_PREFIX)
                || text.startsWith(ANCHOR_PREFIX)
                || text.startsWith(LoadedSkillHistoryResolver.EVICTED_MARKER_PREFIX));
    }

    /**
     * Last-resort deterministic reduction after the normal compaction pipeline.
     * Order matters: spill preserves recoverability, hard clear is lossy but
     * local, then the oldest preserved-tail message is dropped, the summary
     * body is shrunk, and only as a final resort are compaction artifacts
     * removed. Dropping from the head (the previous behavior) deleted the
     * freshly generated summary before touching the large tail that caused
     * the overflow in the first place.
     */
    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：新增摘要优先收缩逻辑，钳制时先缩摘要再动最新尾部；代码来源：AI生成
    /**
     * Shrink compaction artifacts down to {@code floorTokens} before any
     * recent (non-artifact) message is dropped. Returns the updated token
     * total so callers can continue the budget loop without a full rescan.
     */
    private int shrinkArtifactsToFloor(List<Message> result, int historyBudget, TokenCounts counts) {
        int tokens = counts.of(result);
        for (int i = 0; i < result.size() && tokens > historyBudget; i++) {
            Message message = result.get(i);
            if (!isCompactionArtifact(message)) {
                continue;
            }
            int others = tokens - counts.of(message);
            int allowance = Math.max(MIN_ARTIFACT_KEEP_TOKENS, historyBudget - others);
            Message shortened = truncateMessageTextToBudget(message, allowance);
            if (shortened != null && shortened != message) {
                result.set(i, shortened);
                tokens = counts.of(result);
            }
        }
        return tokens;
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：压缩后按剩余预算做最终钳制，并保护摘要与原始目标锚点不被优先删除；代码来源：AI生成
    List<Message> enforcePostCompactionBudget(List<Message> messages, int historyBudget,
                                              String conversationId, String workspaceBasePath) {
        return enforcePostCompactionBudget(messages, historyBudget, conversationId,
                workspaceBasePath, new TokenCounts());
    }

    private List<Message> enforcePostCompactionBudget(List<Message> messages, int historyBudget,
                                                      String conversationId, String workspaceBasePath,
                                                      TokenCounts counts) {
        if (messages == null || messages.isEmpty()) {
            return messages == null ? List.of() : messages;
        }

        List<Message> result = new ArrayList<>(messages);
        int tokens = counts.of(result);
        if (tokens <= historyBudget) {
            return result;
        }

        int spilled = spillEvictToolResults(result, conversationId, workspaceBasePath);
        tokens = counts.of(result);
        if (tokens <= historyBudget) {
            log.info("[ConversationWindow] Post-compaction spill brought history to {} <= {} (spilled={})",
                    tokens, historyBudget, spilled);
            return result;
        }

        int cleared = hardClearToolResults(result);
        tokens = counts.of(result);
        if (tokens <= historyBudget) {
            log.info("[ConversationWindow] Post-compaction hard clear brought history to {} <= {} (cleared={})",
                    tokens, historyBudget, cleared);
            return result;
        }

        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：先把冗长摘要收缩到下限，再决定是否丢最新尾部消息；代码来源：AI生成
        tokens = shrinkArtifactsToFloor(result, historyBudget, counts);
        if (tokens <= historyBudget) {
            log.info("[ConversationWindow] Post-compaction artifact shrink brought history to {} <= {}",
                    tokens, historyBudget);
            return result;
        }

        // Drop the oldest non-artifact message first — that is the front of
        // the protected tail, not the summary we just paid an LLM to create.
        while (tokens > historyBudget) {
            int victim = -1;
            for (int i = 0; i < result.size(); i++) {
                if (!isCompactionArtifact(result.get(i))) {
                    victim = i;
                    break;
                }
            }
            if (victim < 0) {
                break;
            }
            result.remove(victim);
            ToolPairSanitizer.removeOrphans(result);
            tokens = counts.of(result);
        }

        // Shrink artifact bodies before dropping the artifacts themselves.
        for (int i = 0; i < result.size() && tokens > historyBudget; i++) {
            if (!isCompactionArtifact(result.get(i))) {
                continue;
            }
            int others = tokens - counts.of(result.get(i));
            Message shortened = truncateMessageTextToBudget(result.get(i),
                    Math.max(0, historyBudget - others));
            if (shortened != null && shortened != result.get(i)) {
                result.set(i, shortened);
                tokens = counts.of(result);
            }
        }

        // Final resort: drop artifacts from the end so the summary survives
        // longer than the anchor and the skill-eviction marker.
        while (tokens > historyBudget && !result.isEmpty()) {
            result.remove(result.size() - 1);
            tokens = counts.of(result);
        }

        if (tokens > historyBudget) {
            log.warn("[ConversationWindow] Post-compaction clamp could not reach budget: {} > {}",
                    tokens, historyBudget);
        } else {
            log.info("[ConversationWindow] Post-compaction clamp reached history budget: {} <= {}",
                    tokens, historyBudget);
        }
        return result;
    }

    /** Per-call token memo so the same message is never re-scanned 5+ times. */
    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：增加单次窗口适配内的 token 估算缓存，消除重复全量扫描；代码来源：AI生成
    private static final class TokenCounts {
        private final Map<Message, Integer> byMessage = new IdentityHashMap<>();

        int of(List<Message> messages) {
            if (messages == null || messages.isEmpty()) {
                return 0;
            }
            int total = 0;
            for (Message message : messages) {
                total += of(message);
            }
            return total;
        }

        int of(Message message) {
            return message == null ? 0 : byMessage.computeIfAbsent(message, TokenEstimator::estimatePromptTokens);
        }
    }

    /** Truncate the first plain-text message when it alone exceeds the history budget. */
    private static Message truncateMessageTextToBudget(Message message, int budget) {
        if (message == null || message instanceof ToolResponseMessage) {
            return null;
        }
        String text = message.getText();
        if (text == null || text.isEmpty()) {
            return null;
        }
        int allowedTextTokens = Math.max(0, budget - TokenEstimator.PER_MESSAGE_OVERHEAD);
        if (TokenEstimator.estimateTokens(text) <= allowedTextTokens) {
            return null;
        }

        String marker = "\n...[truncated " + text.length() + " chars; "
                + StructuredTruncator.FIDELITY_NOTE + "]...\n";
        int contentTokens = Math.max(0, allowedTextTokens - TokenEstimator.estimateTokens(marker));
        int allowedChars = Math.max(16, contentTokens);
        int head = (int) (allowedChars * 0.6);
        int tail = allowedChars - head;
        String truncated = StructuredTruncator.truncate(text, head, tail, marker);

        if (message instanceof UserMessage) {
            return new UserMessage(truncated);
        }
        if (message instanceof SystemMessage) {
            return new SystemMessage(truncated);
        }
        if (message instanceof AssistantMessage assistant
                && (assistant.getToolCalls() == null || assistant.getToolCalls().isEmpty())) {
            return new AssistantMessage(truncated);
        }
        return null;
    }

    /**
     * 向后兼容：不传 agentId 的旧签名（agentId = null，不触发 Memory 钩子）
     */
    public List<Message> fitToWindow(List<Message> messages, String systemPrompt,
                                     String currentUserMessage,
                                     Integer maxInputTokens, ChatModel chatModel,
                                     String conversationId) {
        return fitToWindow(messages, systemPrompt, currentUserMessage,
                maxInputTokens, chatModel, conversationId, null);
    }

    // ==================== 核心压缩逻辑 ====================

    /**
     * Broadcast a {@code context_usage} snapshot: how much of the effective
     * input window the next LLM call will occupy, split by source (system
     * prompt / tool schemas / history / current input). Values come from
     * {@link TokenEstimator}, so they are heuristic estimates for a gauge,
     * not billing-grade counts — the UI labels them as such. Fired once per
     * window-fit pass (i.e. per reasoning step) and again after compaction
     * completes so the gauge falls back. Silent no-op when no tracker is
     * wired or the window size is unknown.
     */
    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：usage 事件纳入运行时前缀预留，避免 UI 显示的占用低于真实请求；代码来源：AI生成
    private void broadcastContextUsage(String conversationId, int windowTokens,
                                       int systemTokens, int currentTokens,
                                       int historyTokens, int toolsTokens,
                                       int prefixReserveTokens,
                                       boolean willCompact) {
        if (streamTracker == null || conversationId == null || conversationId.isEmpty()
                || windowTokens <= 0) {
            return;
        }
        try {
            int usedTokens = systemTokens + currentTokens + historyTokens + toolsTokens + prefixReserveTokens;
            Map<String, Object> payload = new java.util.LinkedHashMap<>();
            payload.put("windowTokens", windowTokens);
            payload.put("usedTokens", usedTokens);
            payload.put("systemTokens", systemTokens);
            payload.put("currentTokens", currentTokens);
            payload.put("historyTokens", historyTokens);
            payload.put("toolsTokens", toolsTokens);
            payload.put("prefixReserveTokens", prefixReserveTokens);
            payload.put("ratio", windowTokens > 0 ? (double) usedTokens / windowTokens : 0d);
            payload.put("willCompact", willCompact);
            payload.put("timestamp", System.currentTimeMillis());
            streamTracker.broadcastObject(conversationId, "context_usage", payload);
        } catch (Exception e) {
            log.debug("[ConversationWindow] broadcast context_usage failed: {}", e.getMessage());
        }
    }

    /** Broadcast a single compact_status event; silent no-op when no tracker is wired. */
    private void broadcastCompactStatus(String conversationId, String status, Map<String, Object> extra) {
        if (streamTracker == null || conversationId == null || conversationId.isEmpty()) {
            return;
        }
        try {
            Map<String, Object> payload = new java.util.LinkedHashMap<>();
            payload.put("status", status);
            payload.put("timestamp", System.currentTimeMillis());
            if (extra != null) payload.putAll(extra);
            streamTracker.broadcastObject(conversationId, "compact_status", payload);
        } catch (Exception e) {
            log.debug("[ConversationWindow] broadcast compact_status failed: {}", e.getMessage());
        }
    }

    private List<Message> compactMessages(List<Message> messages, int historyBudget,
                                          int tailTokenBudget, ChatModel chatModel,
                                          String conversationId, Long agentId,
                                          int preTokens, long spillsAtEntry,
                                          String trigger, String workspaceBasePath) {
        return compactMessages(messages, historyBudget, tailTokenBudget, chatModel,
                conversationId, agentId, preTokens, spillsAtEntry, trigger,
                workspaceBasePath, new TokenCounts());
    }

    private List<Message> compactMessages(List<Message> messages, int historyBudget,
                                          int tailTokenBudget, ChatModel chatModel,
                                          String conversationId, Long agentId,
                                          int preTokens, long spillsAtEntry,
                                          String trigger, String workspaceBasePath,
                                          TokenCounts counts) {
        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：PTL 等入口可能传 null 会话 ID，统一归一化避免摘要状态 Map 抛 NPE；代码来源：AI生成
        conversationId = normalizeConversationId(conversationId);
        // 修改人:祝奔；时间：2026-12-03T09:59:56.890Z；修改原因/内容：压缩各阶段预算与 compact_status 改用 provider 可见 token 口径，工具响应正文裁剪后可见下降；代码来源：AI生成
        broadcastCompactStatus(conversationId, "start", Map.of(
                "preTokens", preTokens,
                "messagesIn", messages.size(),
                "trigger", trigger
        ));

        // 动态计算尾部保护边界（替代固定 preserveRecentPairs）
        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：尾部保护同时受历史预算约束，避免固定 10 条在小窗口下独占全部预算；代码来源：AI生成
        int headEnd = 0; // 头部保护：暂不保护（system prompt 已在外部计算）
        int tailStart = findTailBoundary(messages, headEnd, tailTokenBudget, historyBudget);

        if (tailStart <= headEnd) {
            log.debug("[ConversationWindow] 消息数不足以拆分，跳过压缩");
            broadcastCompactStatus(conversationId, "skipped",
                    Map.of("reason", "insufficient_messages"));
            return messages;
        }

        // Pair safety: never split an AssistantMessage's tool_calls from its
        // matching ToolResponseMessages. The cut may walk forward (i.e. the
        // tail grows) until every call/response cluster lives on one side of
        // the boundary. If no safe cut survives the walk, skip compaction —
        // a broken pair would 400 every OpenAI-compatible provider, which is
        // strictly worse than letting context cross the budget by one extra
        // turn.
        int pairSafeCut = enforcePairSafeBoundary(messages, headEnd, tailStart);
        if (pairSafeCut <= headEnd) {
            broadcastCompactStatus(conversationId, "skipped",
                    Map.of("reason", "pair_boundary_collapsed"));
            return messages;
        }
        if (pairSafeCut != tailStart) {
            broadcastCompactStatus(conversationId, "pair_safe", Map.of(
                    "movedFrom", tailStart, "movedTo", pairSafeCut));
        }
        tailStart = pairSafeCut;

        List<Message> oldMessages = new ArrayList<>(messages.subList(headEnd, tailStart));
        List<Message> recentMessages = messages.subList(tailStart, messages.size());
        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：skill pin 集合在一次压缩内只计算一次并传给各阶段，避免六次全量扫描；代码来源：AI生成
        Set<String> pinnedSkillIds = selectPinnedSkillResponseIds(oldMessages);

        // ═══ Phase 0: MemoryProvider 钩子 — 在任何有损处理前提取关键信息 ═══
        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：钩子原先在软裁剪/硬清理之后才执行，只能看到被清空的正文；代码来源：AI生成
        String memoryExtraContext = "";
        if (agentId != null && memoryManager != null) {
            try {
                String preserved = memoryManager.onPreCompress(agentId, oldMessages);
                if (preserved != null && !preserved.isBlank()) {
                    memoryExtraContext = preserved;
                    log.debug("[ConversationWindow] MemoryProvider onPreCompress contributed {} chars", preserved.length());
                }
            } catch (Exception e) {
                log.debug("[ConversationWindow] onPreCompress hook failed: {}", e.getMessage());
            }
        }

        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：前置 spill 只处理预算外 SKILL.md，普通工具结果留给无损阶段，修复原地重复调用使该阶段恒为空转的问题；代码来源：AI生成
        int skillSpills = spillEvictToolResults(oldMessages, conversationId, workspaceBasePath,
                true, pinnedSkillIds);
        if (skillSpills > 0) {
            log.info("[ConversationWindow] Pre-compaction skill spill: {} load_skill result(s) preserved on disk",
                    skillSpills);
        }

        // ═══ Phase 1.5: Lossless spill evict — 在有损裁剪前尽量无损落盘 ═══
        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：把无损 spill 提到软裁剪之前，否则大正文会先被裁成 400 字符而失去可恢复性；代码来源：AI生成
        if (toolResultStorage != null) {
            int spilled = spillEvictToolResults(oldMessages, conversationId, workspaceBasePath,
                    false, pinnedSkillIds);
            if (spilled > 0) {
                int afterSpillTokens = counts.of(oldMessages) + counts.of(recentMessages);
                log.info("[ConversationWindow] Phase 1.5 Spill evict: {} results spilled, tokens={}, budget={}",
                        spilled, afterSpillTokens, historyBudget);
                if (afterSpillTokens <= historyBudget) {
                    List<Message> result = new ArrayList<>(oldMessages);
                    result.addAll(recentMessages);
                    broadcastCompactStatus(conversationId, "done", Map.of(
                            "trigger", trigger,
                            "preTokens", preTokens,
                            "postTokens", afterSpillTokens,
                            "strategy", "lossless_spill_evict",
                            "resultsSpilled", spilled
                    ));
                    return result;
                }
            }
        }

        // ═══ Phase 1: Soft Trim — 裁剪旧工具结果 ═══
        int softTrimmed = softTrimToolResults(oldMessages, pinnedSkillIds);
        if (softTrimmed > 0) {
            int afterTrimTokens = counts.of(oldMessages) + counts.of(recentMessages);
            log.info("[ConversationWindow] Phase 1 Soft trim: {} tool results trimmed, tokens={}, budget={}",
                    softTrimmed, afterTrimTokens, historyBudget);
            if (afterTrimTokens <= historyBudget) {
                List<Message> result = new ArrayList<>(oldMessages);
                result.addAll(recentMessages);
                return result;
            }
        }

        // ═══ Phase 2: Hard Clear — 替换所有旧工具结果为占位符 ═══
        int hardCleared = hardClearToolResults(oldMessages, pinnedSkillIds);
        if (hardCleared > 0) {
            int afterClearTokens = counts.of(oldMessages) + counts.of(recentMessages);
            log.info("[ConversationWindow] Phase 2 Hard clear: {} replaced, tokens={}, budget={}",
                    hardCleared, afterClearTokens, historyBudget);
            if (afterClearTokens <= historyBudget) {
                List<Message> result = new ArrayList<>(oldMessages);
                result.addAll(recentMessages);
                return result;
            }
        }

        // ═══ Phase 3: Pre-Prune + LLM 结构化摘要 ═══

        // Pre-prune：在喂给摘要 LLM 前清理旧消息中的工具输出
        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：Phase 2 已把工具输出变成短占位符，重复的 pre-prune 恒为空转，移除该调用；代码来源：AI生成
        List<Message> forSummary = new ArrayList<>(oldMessages);

        // 计算动态摘要预算
        int summaryBudget = computeSummaryBudget(forSummary);

        broadcastCompactStatus(conversationId, "summarize", Map.of(
                "messagesToSummarize", oldMessages.size(),
                "summaryBudget", summaryBudget
        ));

        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：缓存键加入内容指纹与压缩轮次，避免不同内容但相同消息数命中陈旧摘要；并用 per-conversation 锁消除重复 LLM 调用；代码来源：AI生成
        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：改用固定条带锁，避免清理删除锁对象后出现同会话并发摘要；轮次与缓存键移入锁内，防止并发读取到过期轮次；代码来源：AI生成
        Object lock = summaryLockFor(conversationId);
        String summary;
        boolean fromCache = false;
        synchronized (lock) {
            int round = compressionCounts.getOrDefault(conversationId, 0);
            String cacheKey = summaryCacheKey(conversationId, oldMessages, round);
            CachedSummary cached = summaryCache.get(cacheKey);
            if (cached != null && !cached.isExpired(CACHE_TTL_MS)) {
                summary = cached.summary();
                fromCache = true;
                // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：缓存命中也推进轮次并刷新迭代摘要，避免后续压缩永远命中同一份旧摘要；代码来源：AI生成
                previousSummaries.put(conversationId, summary);
                compressionCounts.merge(conversationId, 1, Integer::sum);
                log.debug("[ConversationWindow] 命中摘要缓存, conv={}", conversationId);
                touchSummaryState(conversationId);
            } else {
                summary = generateSummary(forSummary, chatModel, conversationId, summaryBudget, memoryExtraContext);
                if (summary != null) {
                    summaryCache.put(cacheKey, new CachedSummary(summary, System.currentTimeMillis()));
                    int count = compressionCounts.merge(conversationId, 1, Integer::sum);
                    log.info("[ConversationWindow] 生成结构化摘要 ({} 字符, 第 {} 次压缩), 压缩 {} 条旧消息, conv={}",
                            summary.length(), count, oldMessages.size(), conversationId);
                }
                touchSummaryState(conversationId);
            }
        }

        // 组装结果
        List<Message> result = new ArrayList<>();
        boolean anchored = false;
        if (summary != null && !summary.isBlank()) {
            result.add(new UserMessage(SUMMARY_PREFIX + summary));

            // Anchor the original user goal so a long task that paged through
            // dozens of turns can still see what was originally asked. Always
            // as a UserMessage — promoting historical user input to a
            // SystemMessage would be a privilege-escalation risk.
            Message anchor = buildFirstUserAnchor(oldMessages);
            if (anchor != null) {
                result.add(anchor);
                anchored = true;
            }
        } else if (!oldMessages.isEmpty()) {
            // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：降级保留末尾旧消息时清理孤儿 tool_response，避免 provider 400；代码来源：AI生成
            log.warn("[ConversationWindow] 摘要生成失败，降级为保留最近 4 条旧消息, conv={}", conversationId);
            int fallbackKeep = Math.min(4, oldMessages.size());
            result.addAll(oldMessages.subList(oldMessages.size() - fallbackKeep, oldMessages.size()));
            ToolPairSanitizer.removeOrphans(result);
            broadcastCompactStatus(conversationId, "failed", Map.of(
                    "reason", "summary_generation_failed",
                    "fallbackKept", fallbackKeep
            ));
        }
        result.addAll(recentMessages);

        // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段二 A 主线——压缩边界显式标记正文已不可见的 skill，并写入 boundaryMetadata 供 UI/诊断消费；代码来源：AI生成
        Set<String> requestedSkills = LoadedSkillHistoryResolver.extractRequestedSkillNames(oldMessages);
        Set<String> stillVisibleSkills = LoadedSkillHistoryResolver.resolveVisible(result, requestedSkills);
        List<String> evictedSkills = new ArrayList<>();
        for (String skill : requestedSkills) {
            if (!stillVisibleSkills.contains(skill)) {
                evictedSkills.add(skill);
            }
        }
        if (!evictedSkills.isEmpty()) {
            StringBuilder marker = new StringBuilder(LoadedSkillHistoryResolver.EVICTED_MARKER_PREFIX);
            marker.append("SKILL.md bodies evicted from visible context: ");
            for (int i = 0; i < evictedSkills.size(); i++) {
                if (i > 0) marker.append(", ");
                marker.append('`').append(evictedSkills.get(i)).append('`');
            }
            marker.append(". Re-load via load_skill before relying on their instructions.");
            result.add(new SystemMessage(marker.toString()));
        }

        // 压缩后校验
        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：二次裁剪改用缓存估算并保护摘要/锚点，避免按头部删除把刚生成的摘要丢掉；代码来源：AI生成
        int resultTokens = counts.of(result);
        if (resultTokens > historyBudget && result.size() > 2) {
            log.warn("[ConversationWindow] 压缩后仍超预算: {} > {}, 执行二次裁剪", resultTokens, historyBudget);
            result = trimToFit(result, historyBudget, counts);
            resultTokens = counts.of(result);
        }

        // Persist the boundary + announce completion only when the summary
        // actually wrote a row. Failed-summary fallback already broadcast
        // its own event above.
        if (summary != null && !summary.isBlank() && conversationService != null && !fromCache) {
            long spillsThisTurn = (toolResultStorage != null)
                    ? Math.max(0L, toolResultStorage.getSpillCount() - spillsAtEntry)
                    : 0L;
            Map<String, Object> boundaryMetadata = new java.util.LinkedHashMap<>();
            boundaryMetadata.put("trigger", trigger);
            boundaryMetadata.put("preTokens", preTokens);
            boundaryMetadata.put("postTokens", resultTokens);
            boundaryMetadata.put("messagesSummarized", oldMessages.size());
            boundaryMetadata.put("tailKept", recentMessages.size());
            boundaryMetadata.put("toolResultsSpilled", spillsThisTurn);
            // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段二 A 主线——压缩边界报告正文被驱逐的 skill 名单；代码来源：AI生成
            boundaryMetadata.put("evictedSkills", List.copyOf(evictedSkills));
            boundaryMetadata.put("anchored", anchored);
            Long summaryId = null;
            try {
                summaryId = conversationService.saveCompressionSummaryReturningId(
                        conversationId, SUMMARY_PREFIX + summary, oldMessages.size(),
                        boundaryMetadata);
            } catch (Exception e) {
                log.warn("[ConversationWindow] Failed to persist compression boundary: {}", e.getMessage());
            }
            if (summaryId != null) {
                // Mirror the DB row's metadata: the SSE consumer needs the id
                // to deep-link the boundary card without having to refetch.
                boundaryMetadata.put("summaryId", summaryId);
            }
            broadcastCompactStatus(conversationId, "done", boundaryMetadata);
        } else if (summary != null && !summary.isBlank() && fromCache) {
            // Cached summary path — no new DB row, but emit done so the
            // frontend status bar still updates.
            Map<String, Object> cachedMetadata = new java.util.LinkedHashMap<>();
            cachedMetadata.put("preTokens", preTokens);
            cachedMetadata.put("postTokens", resultTokens);
            cachedMetadata.put("messagesSummarized", oldMessages.size());
            cachedMetadata.put("tailKept", recentMessages.size());
            cachedMetadata.put("fromCache", true);
            cachedMetadata.put("evictedSkills", List.copyOf(evictedSkills));
            broadcastCompactStatus(conversationId, "done", cachedMetadata);
        }

        return result;
    }

    // ==================== 动态 Token 预算 ====================

    /**
     * 基于 token 预算动态计算尾部保护边界（替代固定 preserveRecentPairs）。
     * 从消息列表末尾向前累加 token，直到耗尽预算或达到最小消息数。
     */
    private int findTailBoundary(List<Message> messages, int headEnd, int tailTokenBudget) {
        return findTailBoundary(messages, headEnd, tailTokenBudget, Integer.MAX_VALUE);
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：尾部保护同时受历史预算约束，避免固定最小条数独占小窗口导致压缩必然失败；代码来源：AI生成
    private int findTailBoundary(List<Message> messages, int headEnd, int tailTokenBudget, int historyBudget) {
        int n = messages.size();
        if (n <= headEnd + 1) return headEnd;

        int configuredTail = properties == null ? 10 : properties.getProtectLastMinMessages();
        int minTail = Math.min(configuredTail, n - headEnd - 1);
        // 兼容旧配置：如果 protectLastMinMessages 未设置但 preserveRecentPairs 有值
        int pairsBased = properties == null ? 10 : properties.getPreserveRecentPairs() * 2;
        if (pairsBased > minTail) {
            minTail = Math.min(pairsBased, n - headEnd - 1);
        }

        int softCeiling = (int) (tailTokenBudget * 1.5);
        if (historyBudget > 0 && historyBudget < softCeiling) {
            softCeiling = historyBudget;
        }
        // Cap the absolute minimum by what actually fits the ceiling: keeping
        // 10 large messages in an 8k window otherwise consumes the whole budget.
        int fitting = 0;
        int fittingTokens = 0;
        for (int i = n - 1; i >= headEnd; i--) {
            int msgTokens = TokenEstimator.estimatePromptTokens(messages.get(i));
            if (fittingTokens + msgTokens > softCeiling) break;
            fittingTokens += msgTokens;
            fitting++;
        }
        minTail = Math.min(minTail, Math.max(1, fitting));

        int accumulated = 0;
        int cutIdx = n;

        // 修改人:祝奔；时间：2026-12-03T09:59:56.890Z；修改原因/内容：尾部保护边界按 provider 可见 token 统计，工具响应正文参与预算；代码来源：AI生成
        for (int i = n - 1; i >= headEnd; i--) {
            int msgTokens = TokenEstimator.estimatePromptTokens(messages.get(i));
            if (accumulated + msgTokens > softCeiling && (n - i) >= minTail) {
                break;
            }
            accumulated += msgTokens;
            cutIdx = i;
        }

        // 确保至少保留 minTail 条
        int fallbackCut = n - minTail;
        if (cutIdx > fallbackCut) {
            cutIdx = fallbackCut;
        }

        return Math.max(cutIdx, headEnd + 1);
    }

    /**
     * Adjust the candidate boundary so an {@link AssistantMessage}'s
     * {@code toolCalls} are never separated from their matching
     * {@link ToolResponseMessage}s.
     *
     * <p>Walks forward, collecting every {@code tool_call_id}'s assistant
     * index and the indices of its matching responses. Whenever an
     * assistant in the prefix has at least one response in the tail, the
     * cut moves backward to that assistant — pulling the whole cluster
     * into the tail. The walk repeats until convergence because moving
     * the cut can expose pairs that were previously fully in the tail.
     *
     * <p>The method preserves pair integrity above any other concern. If
     * the cut collapses all the way to {@code headEnd}, callers must
     * interpret the return as "skip compaction this turn" — splitting a
     * pair would produce HTTP 400 on every OpenAI-compatible provider,
     * which is a worse failure mode than letting context grow by one turn.
     *
     * <p>An orphan {@code ToolResponseMessage} (id matching no
     * assistant in scope) does not trigger movement; the upstream code
     * paths should never produce one, and logging at WARN gives us a
     * breadcrumb if they ever do.
     *
     * @return adjusted cut index, or {@code headEnd} when no pair-safe
     *         cut larger than {@code headEnd} can be produced.
     */
    // Package-private so unit tests in the same package can drive it directly
    // without standing up a ChatModel + the rest of the compactMessages pipeline.
    int enforcePairSafeBoundary(List<Message> messages, int headEnd, int tailStart) {
        if (tailStart <= headEnd || tailStart >= messages.size()) {
            return tailStart;
        }
        int cut = tailStart;
        int safety = messages.size() + 1; // hard guard against pathological loops
        while (safety-- > 0) {
            // Map: tool_call_id -> earliest assistant index that issued it.
            java.util.Map<String, Integer> assistantIdxById = new java.util.HashMap<>();
            // Map: tool_call_id -> max response index closing it.
            java.util.Map<String, Integer> latestResponseIdxById = new java.util.HashMap<>();

            for (int i = headEnd; i < messages.size(); i++) {
                Message m = messages.get(i);
                if (m instanceof AssistantMessage am && am.getToolCalls() != null) {
                    for (AssistantMessage.ToolCall tc : am.getToolCalls()) {
                        String tid = tc.id();
                        if (tid == null || tid.isEmpty()) continue;
                        // Keep the first occurrence so the cut "snaps" to the
                        // earliest assistant for any duplicated ids; the same
                        // id should never repeat anyway.
                        assistantIdxById.putIfAbsent(tid, i);
                    }
                } else if (m instanceof ToolResponseMessage trm) {
                    for (ToolResponseMessage.ToolResponse r : trm.getResponses()) {
                        String tid = r.id();
                        if (tid == null || tid.isEmpty()) continue;
                        latestResponseIdxById.merge(tid, i, Math::max);
                    }
                }
            }

            // Find the earliest in-prefix assistant whose pair is split.
            int earliestSplitAssistant = Integer.MAX_VALUE;
            for (var e : assistantIdxById.entrySet()) {
                String id = e.getKey();
                int aIdx = e.getValue();
                Integer rIdx = latestResponseIdxById.get(id);
                if (rIdx == null) {
                    // Assistant issued a call but no response — orphan call,
                    // would already break the provider. Not a pair-split, ignore.
                    continue;
                }
                if (aIdx < cut && rIdx >= cut && aIdx < earliestSplitAssistant) {
                    earliestSplitAssistant = aIdx;
                }
                if (aIdx >= cut && rIdx < cut) {
                    log.warn("[ConversationWindow] Orphan tool response in prefix without preceding assistant in tail (id={}); leaving boundary alone",
                            id);
                }
            }

            if (earliestSplitAssistant == Integer.MAX_VALUE) {
                break; // converged: no splits remain
            }
            cut = earliestSplitAssistant;
        }

        if (cut <= headEnd) {
            log.info("[ConversationWindow] Pair-safe boundary collapsed to {} for conv: skipping compaction this turn to avoid splitting a tool_call ↔ tool_response pair",
                    headEnd);
            return headEnd;
        }

        int prefixSize = cut - headEnd;
        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：配置对象可能为 null（直接构造的测试/嵌入场景），读取 pair-safe 最小前缀时补默认值；代码来源：AI生成
        int minPrefix = properties == null ? 0 : Math.max(0, properties.getPairSafeMinPrefixToCompact());
        if (prefixSize < minPrefix) {
            log.info("[ConversationWindow] Pair-safe boundary left {} prefix message(s) (< minPrefix={}); skipping compaction",
                    prefixSize, minPrefix);
            return headEnd;
        }

        if (cut != tailStart) {
            log.info("[ConversationWindow] Pair-safe boundary moved {} -> {} to keep tool_call ↔ tool_response pairs intact",
                    tailStart, cut);
        }
        return cut;
    }

    /**
     * Build an anchor message replaying the first <em>real</em> user input
     * found in the compressed prefix. "Real" here excludes prior
     * compaction artifacts ({@link #SUMMARY_PREFIX} / {@link #ANCHOR_PREFIX}
     * messages from earlier rounds), because anchoring the previous
     * summary defeats the purpose — the model would just see "[Original
     * goal] [上下文压缩] …" pointing at compressor output, not at the user's
     * actual request.
     *
     * <p>Sizing rules:
     * <ul>
     *   <li>≤ {@code firstUserAnchorMaxTokens}: keep the original text verbatim.</li>
     *   <li>≤ 3× the budget: head+tail truncate to the budget so most of
     *       the prompt-cache benefit survives.</li>
     *   <li>&gt; 3× the budget: degrade to a 200-char pointer line so we
     *       don't blow prompt cache or the summary budget on a single
     *       message that was probably a pasted spec the model can re-read
     *       from the workspace anyway.</li>
     * </ul>
     *
     * <p>Always returns a {@link UserMessage}. {@code null} when anchoring
     * is disabled, no real first user exists in the prefix, or the body is
     * blank.
     *
     * <p>Package-private for direct unit testing — the surrounding
     * {@link #compactMessages} path needs a ChatModel and the whole
     * structured-summary pipeline, which the anchor logic does not.
     */
    Message buildFirstUserAnchor(List<Message> oldMessages) {
        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：配置对象可能为 null，此时按默认开启锚点处理，避免 NPE；代码来源：AI生成
        if (properties != null && !properties.isFirstUserAnchorEnabled()) {
            return null;
        }
        UserMessage firstUser = null;
        for (Message m : oldMessages) {
            if (!(m instanceof UserMessage um)) continue;
            String text = um.getText();
            if (text == null) continue;
            // Skip synthetic prior-round artifacts.
            if (text.startsWith(SUMMARY_PREFIX) || text.startsWith(ANCHOR_PREFIX)) {
                continue;
            }
            firstUser = um;
            break;
        }
        if (firstUser == null) return null;

        String text = firstUser.getText();
        if (text == null || text.isBlank()) return null;

        int maxAnchorTokens = Math.max(40, properties.getFirstUserAnchorMaxTokens());
        int textTokens = TokenEstimator.estimateTokens(text);

        if (textTokens <= maxAnchorTokens) {
            return new UserMessage(ANCHOR_PREFIX + text);
        }

        // > 3× budget: cheap pointer line so we don't pay token tax for a
        // gigantic pasted spec. The model still knows the original goal
        // existed without seeing the full body.
        if (textTokens > maxAnchorTokens * 3L) {
            int pointerChars = Math.min(text.length(), 200);
            String pointer = text.substring(0, pointerChars).stripTrailing()
                    + (text.length() > pointerChars ? "..." : "");
            log.info("[ConversationWindow] First-user anchor downgraded to pointer ({} tokens > 3× budget {})",
                    textTokens, maxAnchorTokens);
            return new UserMessage(ANCHOR_PREFIX + pointer);
        }

        // Within 3× — head+tail truncate to the budget. The 2 chars/token
        // ratio is a deliberate over-estimate so the anchor never inflates
        // past the configured budget on ASCII-heavy input.
        int budgetChars = Math.max(160, maxAnchorTokens * 2);
        if (budgetChars >= text.length()) {
            return new UserMessage(ANCHOR_PREFIX + text);
        }
        int headLen = (int) (budgetChars * 0.6);
        int tailLen = Math.max(40, budgetChars - headLen - 40);
        if (headLen + tailLen >= text.length()) {
            return new UserMessage(ANCHOR_PREFIX + text);
        }
        String truncated = text.substring(0, headLen)
                + "\n...[" + (text.length() - headLen - tailLen) + " chars truncated]...\n"
                + text.substring(text.length() - tailLen);
        log.info("[ConversationWindow] First-user anchor head+tail truncated ({} -> ~{} chars)",
                text.length(), truncated.length());
        return new UserMessage(ANCHOR_PREFIX + truncated);
    }

    /**
     * 计算摘要 token 预算：被压缩内容 token 的 20%，并受 LLM maxToken 上限约束。
     */
    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：摘要预算单位由字符改为 token 并与 summaryMaxTokens 对齐，避免中文 3000 字符预算被 800 maxToken 截断；代码来源：AI生成
    private int computeSummaryBudget(List<Message> turnsToSummarize) {
        int contentTokens = TokenEstimator.estimatePromptTokens(turnsToSummarize);
        if (properties == null) {
            return 800;
        }
        int budget = (int) (contentTokens * properties.getSummaryBudgetRatio());
        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：摘要预算下限不得高于被压缩内容自身 token，避免几十 token 的内容生成 500 token 摘要；代码来源：AI生成
        int configuredFloor = Math.min(properties.getSummaryBudgetFloor(), properties.getSummaryMaxTokens());
        int floor = Math.min(configuredFloor, Math.max(1, contentTokens));
        int ceiling = Math.min(properties.getSummaryBudgetCeiling(), properties.getSummaryMaxTokens());
        return Math.max(1, Math.max(floor, Math.min(budget, ceiling)));
    }

    // ==================== 工具结果处理 ====================

    /**
     * Backwards-compatible overload — older tool results that are oversized
     * stay verbatim because no {@link ToolResultStorage} target is in
     * scope. New call sites should use the 3-arg overload with explicit
     * {@code conversationId} and {@code workspaceBasePath} so oversized
     * bodies can be spilled to disk and recovered via {@code read_file}.
     */
    public List<Message> pruneOldToolResultsForModelInput(List<Message> messages) {
        return pruneOldToolResultsForModelInput(messages, null, null);
    }

    /**
     * Walk the messages newest-to-oldest, keeping the latest tool response
     * verbatim and applying space-saving rewrites to older ones:
     *
     * <ol>
     *   <li>Bodies already starting with {@link ToolResultStorage#SPILL_MARKER_PREFIX}
     *       were spilled at tool-execution time — pass through untouched.</li>
     *   <li>If a body matches an identical body already seen in a newer turn,
     *       replace it with a short "duplicate tool output omitted" placeholder
     *       (only above {@link #DEDUP_MIN_CHARS} so we don't bloat tiny acks).</li>
     *   <li>Otherwise, when a {@link ToolResultStorage} is wired and a
     *       conversation id is available, try
     *       {@link ToolResultStorage#persistIfOversized} to spill the raw
     *       bytes to disk and replace the inline body with a preview + path
     *       so the model can read_file the original on demand.</li>
     *   <li>If none of the above apply, leave the body verbatim. Bodies
     *       under the spill threshold or running without a storage hook are
     *       preserved exactly — the lossy "summarized for model context"
     *       single-liner that used to fire here destroyed enough context
     *       on long tasks to be the wrong default.</li>
     * </ol>
     *
     * <p>{@link #PRUNE_EXEMPT_TOOLS} delegations still bypass everything;
     * {@code load_skill} bodies only bypass while inside the pin budget.
     *
     * @param messages          full conversation in chronological order
     * @param conversationId    used to scope spill files; {@code null} disables spill
     * @param workspaceBasePath used to locate the spill directory; {@code null}
     *                          falls back through the storage's resolveBaseDir chain
     */
    public List<Message> pruneOldToolResultsForModelInput(List<Message> messages,
                                                          String conversationId,
                                                          String workspaceBasePath) {
        if (messages == null || messages.isEmpty()) {
            return messages;
        }
        int latestToolResponseIndex = -1;
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i) instanceof ToolResponseMessage) {
                latestToolResponseIndex = i;
                break;
            }
        }
        if (latestToolResponseIndex <= 0) {
            return messages;
        }

        boolean canSpill = toolResultStorage != null
                && conversationId != null && !conversationId.isEmpty();

        List<Message> pruned = new ArrayList<>(messages);
        // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段三 C——预裁剪按 pin 预算保留最新 skill 正文，预算外走 spill 而非重复/丢失；代码来源：AI生成
        Set<String> pinnedSkillIds = selectPinnedSkillResponseIds(messages);
        // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：去重集合改存内容指纹，避免把大段工具正文作为 HashSet key 长期占用内存；代码来源：AI生成
        java.util.Set<Long> seenLargeOutputs = new java.util.HashSet<>();
        int changed = 0;
        int spilled = 0;
        for (int i = pruned.size() - 1; i >= 0; i--) {
            if (!(pruned.get(i) instanceof ToolResponseMessage trm)) {
                continue;
            }
            List<ToolResponseMessage.ToolResponse> newResponses = new ArrayList<>();
            boolean messageChanged = false;
            for (ToolResponseMessage.ToolResponse r : trm.getResponses()) {
                String data = r.responseData();
                String name = r.name();
                // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段三 C——最新响应保真不覆盖 skill pin 预算，预算外最新 SKILL.md 也必须 spill；代码来源：AI生成
                boolean keepFull = i == latestToolResponseIndex
                        && !(LOAD_SKILL_TOOL.equals(name) && !pinnedSkillIds.contains(r.id()));
                boolean protectedResponse = isProtectedToolResponse(r, pinnedSkillIds);
                boolean alreadySpilled = isSpillMarker(r);

                // Pass through: the latest response, pinned skills, delegations,
                // empty bodies and already-spilled previews.
                if (keepFull || protectedResponse || data == null || data.isEmpty() || alreadySpilled) {
                    newResponses.add(r);
                    if (data != null && data.length() > DEDUP_MIN_CHARS) {
                        seenLargeOutputs.add(outputFingerprint(data));
                    }
                    continue;
                }

                // Dedup: identical body seen in a later turn already. Skill
                // bodies are deliberately excluded — an unpinned SKILL.md must
                // be spilled with a path, not replaced by a pointer-less dedup line.
                if (!LOAD_SKILL_TOOL.equals(name)
                        && data.length() > DEDUP_MIN_CHARS && seenLargeOutputs.contains(outputFingerprint(data))) {
                    String replacement = "[" + name
                            + "] duplicate tool output omitted; same content appeared later.";
                    newResponses.add(new ToolResponseMessage.ToolResponse(r.id(), name, replacement));
                    messageChanged = true;
                    continue;
                }

                // Spill on demand: route oversized bodies to disk so the model
                // can read_file them rather than losing them to a lossy summary.
                if (canSpill) {
                    String candidate = LOAD_SKILL_TOOL.equals(name)
                            ? toolResultStorage.persistSkillIfNeeded(
                                    data, name, r.id(), conversationId, workspaceBasePath)
                            : toolResultStorage.persistIfOversized(
                                    data, name, r.id(), conversationId, workspaceBasePath);
                    if (candidate != null
                            && candidate.startsWith(ToolResultStorage.SPILL_MARKER_PREFIX)) {
                        newResponses.add(new ToolResponseMessage.ToolResponse(r.id(), name, candidate));
                        seenLargeOutputs.add(outputFingerprint(data));
                        messageChanged = true;
                        spilled++;
                        continue;
                    }
                    // returned unchanged: under threshold, excluded tool, or write failed.
                    // Fall through to "keep verbatim".
                }

                // Default: keep the body verbatim. Better to send a few extra
                // tokens than to silently destroy data the model might need.
                newResponses.add(r);
                if (data.length() > DEDUP_MIN_CHARS) {
                    seenLargeOutputs.add(outputFingerprint(data));
                }
            }
            if (messageChanged) {
                pruned.set(i, ToolResponseMessage.builder().responses(newResponses).build());
                changed++;
            }
        }
        if (changed > 0) {
            log.info("[ConversationWindow] Pruned {} older tool response message(s) ({} spilled to disk) before model request",
                    changed, spilled);
        }
        return changed > 0 ? pruned : messages;
    }

    /**
     * Spill-marker responses already point at an on-disk full copy via
     * {@code path=...} in their body. Trimming, replacing, or pre-pruning
     * them would destroy the very pointer the model needs to recover the
     * original output with {@code read_file} — which is the whole reason
     * we spilled in the first place. All three compaction phases consult
     * this guard before touching a response.
     */
    static boolean isSpillMarker(ToolResponseMessage.ToolResponse r) {
        return r != null
                && r.responseData() != null
                && r.responseData().startsWith(ToolResultStorage.SPILL_MARKER_PREFIX);
    }

    /**
     * Move 4 — exempt tools ({@link #PRUNE_EXEMPT_TOOLS}) must bypass every
     * compaction phase, not just the size-based and age-based passes. Their
     * outputs are not replayable (sub-agent delegations run independent LLM
     * sessions) or not safely recoverable (load_skill returns the SKILL.md
     * snapshot at load time, which the author may have edited since). Trimming
     * or clearing them in Phase 1/2/3 silently drops the skill's constraints
     * and the sub-agent's transcript — the root cause of the
     * "compression causes attention failure" symptom.
     */
    static boolean isExemptTool(ToolResponseMessage.ToolResponse r) {
        return r != null
                && r.name() != null
                && PRUNE_EXEMPT_TOOLS.contains(r.name());
    }

    // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段三 C——按“最新优先 + 总量上限”挑选可原文保留的 load_skill 响应，其余响应走 spill；代码来源：AI生成
    /**
     * Pick the newest load_skill responses whose combined body stays inside
     * the configured pin budget. A single body larger than the remaining
     * budget is not pinned at all; it must be spilled instead of consuming
     * the whole context window.
     */
    private Set<String> selectPinnedSkillResponseIds(List<Message> messages) {
        Set<String> pinned = new LinkedHashSet<>();
        if (messages == null || messages.isEmpty()) {
            return pinned;
        }
        int maxCount = skillPinMaxCount();
        int maxChars = skillPinMaxChars();
        if (maxCount <= 0 || maxChars <= 0) {
            return pinned;
        }
        long usedChars = 0;
        // Newest first: the most recently loaded skill is the one the model
        // is most likely to be acting on right now.
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (!(messages.get(i) instanceof ToolResponseMessage trm) || trm.getResponses() == null) {
                continue;
            }
            List<ToolResponseMessage.ToolResponse> responses = trm.getResponses();
            for (int j = responses.size() - 1; j >= 0; j--) {
                ToolResponseMessage.ToolResponse r = responses.get(j);
                if (r == null || !LOAD_SKILL_TOOL.equals(r.name()) || isSpillMarker(r)
                        || r.id() == null || pinned.contains(r.id())) {
                    continue;
                }
                String body = r.responseData();
                if (body == null || body.isBlank() || pinned.size() >= maxCount) {
                    continue;
                }
                if (usedChars + body.length() > maxChars) {
                    continue;
                }
                pinned.add(r.id());
                usedChars += body.length();
            }
        }
        return pinned;
    }

    /** Delegations stay unconditionally exempt; skill bodies only when pinned. */
    private boolean isProtectedToolResponse(ToolResponseMessage.ToolResponse r, Set<String> pinnedSkillIds) {
        if (r == null) {
            return false;
        }
        if (isSpillMarker(r)) {
            return true; // never destroy the read_file pointer
        }
        if (LOAD_SKILL_TOOL.equals(r.name())) {
            return pinnedSkillIds != null && pinnedSkillIds.contains(r.id());
        }
        return isExemptTool(r);
    }

    /** Try to spill an unpinned SKILL.md body; returns the original on any failure. */
    private String persistSkillIfNeeded(ToolResponseMessage.ToolResponse r, Set<String> pinnedSkillIds,
                                        String conversationId, String workspaceBasePath) {
        if (r == null || toolResultStorage == null || isSpillMarker(r)
                || conversationId == null || conversationId.isBlank()
                || (pinnedSkillIds != null && pinnedSkillIds.contains(r.id()))) {
            return r == null ? null : r.responseData();
        }
        return toolResultStorage.persistSkillIfNeeded(
                r.responseData(), r.name(), r.id(), conversationId, workspaceBasePath);
    }

    private int skillPinMaxCount() {
        return properties == null ? DEFAULT_SKILL_PIN_MAX_COUNT : properties.getSkillPinMaxCount();
    }

    private int skillPinMaxChars() {
        return properties == null ? DEFAULT_SKILL_PIN_MAX_CHARS : properties.getSkillPinMaxChars();
    }

    /**
     * Age-based compaction. Replace bodies of all tool responses older than
     * the {@code keepRecentN} most recent with a one-line placeholder, while
     * preserving the toolCallId and tool name so the assistant/tool pairing
     * remains valid and the model still sees "I called X earlier" in history.
     *
     * <p>Complementary to {@link #pruneOldToolResultsForModelInput}: that pass
     * targets oversized or duplicate bodies regardless of age (and may spill
     * to disk); this one targets aged bodies regardless of size. Both can run
     * in any order — the intersection collapses to the same placeholder.
     *
     * <p>Spill-marker bodies retain their on-disk {@code path=} pointer
     * inside the placeholder so a later {@code read_file} can still recover
     * the original output. {@link #PRUNE_EXEMPT_TOOLS} (sub-agent delegations)
     * bypass the pass entirely — their transcripts are not replayable.
     *
     * @param messages     full conversation in chronological order
     * @param keepRecentN  number of newest {@link ToolResponseMessage}s kept
     *                     verbatim; older ones are compacted. Negative or zero
     *                     disables the pass.
     */
    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：复用一次计算出的 skill pin 集合，避免重复全量扫描；代码来源：AI生成
    public List<Message> compactAgedToolResponses(List<Message> messages, int keepRecentN) {
        return compactAgedToolResponses(messages, keepRecentN, selectPinnedSkillResponseIds(messages));
    }

    private List<Message> compactAgedToolResponses(List<Message> messages, int keepRecentN,
                                                    Set<String> pinnedSkillIds) {
        if (messages == null || messages.isEmpty() || keepRecentN <= 0) {
            return messages;
        }
        List<Message> out = new ArrayList<>(messages);
        int seen = 0;
        int compacted = 0;
        boolean anyChange = false;
        for (int i = out.size() - 1; i >= 0; i--) {
            if (!(out.get(i) instanceof ToolResponseMessage trm)) {
                continue;
            }
            if (seen < keepRecentN) {
                seen++;
                continue;
            }
            seen++;

            List<ToolResponseMessage.ToolResponse> newResponses =
                    new ArrayList<>(trm.getResponses().size());
            boolean messageChanged = false;
            for (ToolResponseMessage.ToolResponse r : trm.getResponses()) {
                String body = r.responseData();
                String name = r.name();
                if (isProtectedToolResponse(r, pinnedSkillIds) || body == null || body.isEmpty()) {
                    newResponses.add(r);
                    continue;
                }
                String placeholder = LOAD_SKILL_TOOL.equals(name)
                        ? buildEvictedSkillPlaceholder(body)
                        : buildAgedPlaceholder(name, body);
                if (placeholder.length() < body.length()) {
                    newResponses.add(new ToolResponseMessage.ToolResponse(r.id(), name, placeholder));
                    messageChanged = true;
                    compacted++;
                } else {
                    // Body is already shorter than the placeholder would be —
                    // collapsing it would only add tokens. Keep verbatim.
                    newResponses.add(r);
                }
            }
            if (messageChanged) {
                out.set(i, ToolResponseMessage.builder().responses(newResponses).build());
                anyChange = true;
            }
        }
        if (compacted > 0) {
            log.info("[ConversationWindow] Aged-compacted {} tool response entries (keepRecent={}) before model request",
                    compacted, keepRecentN);
        }
        return anyChange ? out : messages;
    }

    // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段三 C——skill 正文被驱逐时给出重载提示，并在已 spill 时保留磁盘路径；代码来源：AI生成
    /** Placeholder for a load_skill body outside the inline pin budget. */
    static String buildEvictedSkillPlaceholder(String body) {
        String base = buildAgedPlaceholder(LOAD_SKILL_TOOL, body);
        boolean spilled = body != null && body.startsWith(ToolResultStorage.SPILL_MARKER_PREFIX);
        return base + (spilled
                ? " SKILL.md body is on disk above; use read_file if you need the exact original snapshot, "
                        + "or call load_skill again for the current version."
                : " SKILL.md body is no longer in context; call load_skill again before relying on its instructions.");
    }

    /**
     * Build the one-line "old tool output cleared" body. When the original
     * was a spill marker, extract its {@code path=} hint so the model can
     * still recover the full output via {@code read_file} on demand.
     */
    static String buildAgedPlaceholder(String toolName, String body) {
        String safeName = (toolName == null || toolName.isBlank()) ? "tool" : toolName;
        if (body != null && body.startsWith(ToolResultStorage.SPILL_MARKER_PREFIX)) {
            int idx = body.indexOf(" path=");
            if (idx >= 0) {
                int end = body.indexOf('\n', idx);
                String path = (end > 0 ? body.substring(idx + 6, end) : body.substring(idx + 6)).trim();
                if (!path.isEmpty()) {
                    return "[Old tool output cleared — '" + safeName
                            + "' result was spilled to " + path
                            + "; use read_file on that path if you still need it.]";
                }
            }
        }
        return "[Old tool output cleared — '" + safeName
                + "' can be called again if its result is needed.]";
    }

    /**
     * One-line informative summary for a cleared tool result: tool name,
     * original size, and the first line as a gist. Far more useful to the
     * model than a bare "removed" marker — it can decide whether re-running
     * the tool is worth it without guessing what the output was.
     */
    static String buildInformativeCleared(String toolName, String body) {
        String safeName = (toolName == null || toolName.isBlank()) ? "tool" : toolName;
        int length = body == null ? 0 : body.length();
        String gist = "";
        if (body != null) {
            for (String line : body.split("\n", 8)) {
                String candidate = line.strip();
                if (!candidate.isEmpty()) {
                    gist = candidate.length() > 80 ? candidate.substring(0, 80) + "…" : candidate;
                    break;
                }
            }
        }
        StringBuilder sb = new StringBuilder("[").append(safeName)
                .append(" → ").append(length).append(" chars, cleared to save context");
        if (!gist.isEmpty()) {
            sb.append("; began: \"").append(gist).append('"');
        }
        return sb.append("; call the tool again if the result is still needed]").toString();
    }

    /**
     * Phase 1 - Soft trim：对工具结果做 head+tail 裁剪（保留首尾各 200 字符）。
     * <p>Spill-marker responses are left untouched so their on-disk pointer
     * survives intact across compaction.
     */
    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：复用一次计算出的 skill pin 集合，避免每个压缩阶段重复全量扫描；代码来源：AI生成
    int softTrimToolResults(List<Message> messages) {
        return softTrimToolResults(messages, selectPinnedSkillResponseIds(messages));
    }

    int softTrimToolResults(List<Message> messages, Set<String> pinnedSkillIds) {
        int trimmed = 0;
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i) instanceof ToolResponseMessage trm) {
                List<ToolResponseMessage.ToolResponse> newResponses = new ArrayList<>();
                boolean changed = false;
                for (ToolResponseMessage.ToolResponse r : trm.getResponses()) {
                    if (isSpillMarker(r)) {
                        // Pointer + preview already; trimming would lose the path.
                        newResponses.add(r);
                        continue;
                    }
                    if (isProtectedToolResponse(r, pinnedSkillIds)
                            || LOAD_SKILL_TOOL.equals(r.name())) {
                        // Pinned skill bodies and delegations pass through;
                        // unpinned skill bodies are left intact here so the
                        // lossless spill phase can still see the full text.
                        newResponses.add(r);
                        continue;
                    }
                    String data = r.responseData();
                    if (data != null && data.length() > 500) {
                        String marker = "\n...[trimmed " + data.length() + " chars; "
                                + StructuredTruncator.FIDELITY_NOTE + "]...\n";
                        newResponses.add(new ToolResponseMessage.ToolResponse(
                                r.id(), r.name(), StructuredTruncator.truncate(data, 200, 200, marker)));
                        changed = true;
                    } else {
                        newResponses.add(r);
                    }
                }
                if (changed) {
                    messages.set(i, ToolResponseMessage.builder().responses(newResponses).build());
                    trimmed++;
                }
            }
        }
        return trimmed;
    }

    /**
     * Phase 2 - Hard clear：将所有旧工具结果替换为占位符。
     * <p>Spill-marker responses are left untouched so the on-disk pointer
     * survives — a placeholder here would force the model to abandon a
     * tool output it could otherwise recover via {@code read_file}.
     */
    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：复用一次计算出的 skill pin 集合，避免每个压缩阶段重复全量扫描；代码来源：AI生成
    int hardClearToolResults(List<Message> messages) {
        return hardClearToolResults(messages, selectPinnedSkillResponseIds(messages));
    }

    int hardClearToolResults(List<Message> messages, Set<String> pinnedSkillIds) {
        int cleared = 0;
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i) instanceof ToolResponseMessage trm) {
                boolean changed = false;
                List<ToolResponseMessage.ToolResponse> replaced = new ArrayList<>(trm.getResponses().size());
                for (ToolResponseMessage.ToolResponse r : trm.getResponses()) {
                    if (isSpillMarker(r)) {
                        replaced.add(r);
                        continue;
                    }
                    if (isProtectedToolResponse(r, pinnedSkillIds)) {
                        // Pinned skills / delegations / spill pointers survive Phase 2.
                        replaced.add(r);
                        continue;
                    }
                    String placeholder = LOAD_SKILL_TOOL.equals(r.name())
                            ? buildEvictedSkillPlaceholder(r.responseData())
                            : buildInformativeCleared(r.name(), r.responseData());
                    replaced.add(new ToolResponseMessage.ToolResponse(r.id(), r.name(), placeholder));
                    changed = true;
                }
                if (changed) {
                    messages.set(i, ToolResponseMessage.builder().responses(replaced).build());
                    cleared++;
                }
            }
        }
        return cleared;
    }

    /**
     * Phase 3 Pre-prune：在 LLM 摘要前，将工具输出替换为占位符（减少摘要输入 token）。
     * <p>Spill-marker responses are left untouched so the summary input
     * still has the on-disk path the model might cite back in its summary.
     */
    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：复用一次计算出的 skill pin 集合，避免每个压缩阶段重复全量扫描；代码来源：AI生成
    int prePruneForSummary(List<Message> messages) {
        return prePruneForSummary(messages, selectPinnedSkillResponseIds(messages));
    }

    int prePruneForSummary(List<Message> messages, Set<String> pinnedSkillIds) {
        int pruned = 0;
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i) instanceof ToolResponseMessage trm) {
                // Move 4: skip the entire ToolResponseMessage if every
                // response is either a spill marker or an exempt tool —
                // there's nothing to prune.
                boolean hasSubstantial = trm.getResponses().stream()
                        .anyMatch(r -> !isProtectedToolResponse(r, pinnedSkillIds)
                                && r.responseData() != null
                                && r.responseData().length() > 200);
                if (hasSubstantial) {
                    List<ToolResponseMessage.ToolResponse> placeholders = new ArrayList<>(trm.getResponses().size());
                    for (ToolResponseMessage.ToolResponse r : trm.getResponses()) {
                        if (isSpillMarker(r)) {
                            placeholders.add(r);
                            continue;
                        }
                        if (isProtectedToolResponse(r, pinnedSkillIds)) {
                            // Pinned skills / delegations / spill pointers survive Phase 3.
                            placeholders.add(r);
                            continue;
                        }
                        String placeholder = LOAD_SKILL_TOOL.equals(r.name())
                                ? buildEvictedSkillPlaceholder(r.responseData())
                                : "[旧工具输出已清理以节省上下文空间]";
                        placeholders.add(new ToolResponseMessage.ToolResponse(r.id(), r.name(), placeholder));
                    }
                    messages.set(i, ToolResponseMessage.builder().responses(placeholders).build());
                    pruned++;
                }
            }
        }
        return pruned;
    }

    /**
     * Move 4 — Phase 2.7 lossless spill evict. Walks {@code messages} and
     * spills each non-exempt, non-spilled, oversized tool result to disk via
     * {@link ToolResultStorage#persistIfOversized}, replacing the body with
     * a compact spill marker (preview + on-disk path). The model can recover
     * the original via {@code read_file} on the path.
     *
     * <p>Unlike Phase 1/2 (which trim/clear in place), this phase is
     * <em>lossless</em>: the full output is preserved on disk. The token
     * savings come from replacing a multi-KB body with a ~200-char preview.
     * When the savings are enough to land under {@code historyBudget}, the
     * caller skips the LLM summary entirely — avoiding its token cost,
     * latency, and lossy compression.
     *
     * <p>Skips:
     * <ul>
     *   <li>Pinned skill bodies and non-replayable delegations; unpinned
     *       {@code load_skill} bodies use the skill-specific spill path.</li>
     *   <li>Already-spilled markers — re-spilling would just overwrite the
     *       same file.</li>
     *   <li>Bodies under {@code perResultThresholdChars} — too small to
     *       benefit from spilling (the marker preview is comparable in size).</li>
     * </ul>
     *
     * @return number of tool responses actually spilled to disk
     */
    int spillEvictToolResults(List<Message> messages, String conversationId,
                              String workspaceBasePath) {
        return spillEvictToolResults(messages, conversationId, workspaceBasePath,
                false, selectPinnedSkillResponseIds(messages));
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：新增 skillsOnly 与预计算 pin 集合重载，使前置 skill spill 与通用无损 spill 职责分离；代码来源：AI生成
    int spillEvictToolResults(List<Message> messages, String conversationId,
                              String workspaceBasePath, boolean skillsOnly,
                              Set<String> pinnedSkillIds) {
        if (toolResultStorage == null || conversationId == null || conversationId.isBlank()) {
            return 0;
        }
        int spilled = 0;
        for (int i = 0; i < messages.size(); i++) {
            if (!(messages.get(i) instanceof ToolResponseMessage trm)) continue;
            List<ToolResponseMessage.ToolResponse> newResponses = new ArrayList<>();
            boolean changed = false;
            for (ToolResponseMessage.ToolResponse r : trm.getResponses()) {
                if (skillsOnly && !LOAD_SKILL_TOOL.equals(r.name())) {
                    newResponses.add(r);
                    continue;
                }
                if (isProtectedToolResponse(r, pinnedSkillIds)) {
                    newResponses.add(r);
                    continue;
                }
                String data = r.responseData();
                if (data == null || data.isEmpty()) {
                    newResponses.add(r);
                    continue;
                }
                String spilledBody = LOAD_SKILL_TOOL.equals(r.name())
                        ? toolResultStorage.persistSkillIfNeeded(
                                data, r.name(), r.id(), conversationId, workspaceBasePath)
                        : toolResultStorage.persistIfOversized(
                                data, r.name(), r.id(), conversationId, workspaceBasePath);
                if (spilledBody != data) {
                    // persistIfOversized replaced the body with a spill marker
                    newResponses.add(new ToolResponseMessage.ToolResponse(
                            r.id(), r.name(), spilledBody));
                    changed = true;
                    spilled++;
                } else {
                    newResponses.add(r);
                }
            }
            if (changed) {
                messages.set(i, ToolResponseMessage.builder().responses(newResponses).build());
            }
        }
        return spilled;
    }

    // ==================== LLM 摘要生成（结构化 + 迭代更新） ====================

    /**
     * 生成结构化摘要。支持首次压缩和迭代更新两种模式。
     * 包含冷却机制：LLM 调用失败后 10 分钟内不重试。
     */
    private String generateSummary(List<Message> oldMessages, ChatModel chatModel,
                                   String conversationId, int summaryBudget,
                                   String memoryExtraContext) {
        // 冷却检查
        if (isInSummaryCooldown(conversationId)) {
            log.info("[ConversationWindow] 摘要在冷却中，跳过 LLM 调用, conv={}", conversationId);
            return null;
        }

        try {
            String conversationText = serializeForSummary(oldMessages);

            // 如果 MemoryProvider 有额外上下文，追加到对话文本中
            if (memoryExtraContext != null && !memoryExtraContext.isBlank()) {
                conversationText += "\n\n[Memory Provider 补充上下文]\n" + memoryExtraContext;
            }

            String previousSummary = previousSummaries.get(conversationId);
            String systemPrompt;
            String userPrompt;

            // System prompt always carries the budget directive; both branches
            // must replace the placeholder. The previous code applied the
            // replace only on the first-compression branch, so iterative-mode
            // calls leaked the literal "{summary_budget}" string to the LLM.
            systemPrompt = STRUCTURED_SUMMARY_SYSTEM
                    .replace("{summary_budget}", String.valueOf(summaryBudget));
            if (previousSummary != null) {
                // Iterative update: previous summary + new turns.
                userPrompt = STRUCTURED_SUMMARY_UPDATE
                        .replace("{previous_summary}", previousSummary)
                        .replace("{conversation}", conversationText);
                log.debug("[ConversationWindow] 使用迭代更新模式（第 {} 次压缩）, conv={}",
                        compressionCounts.getOrDefault(conversationId, 0) + 1, conversationId);
            } else {
                userPrompt = STRUCTURED_SUMMARY_USER
                        .replace("{conversation}", conversationText);
                log.debug("[ConversationWindow] 使用首次压缩模式, conv={}", conversationId);
            }

            List<Message> promptMessages = new ArrayList<>();
            promptMessages.add(new SystemMessage(systemPrompt));
            promptMessages.add(new UserMessage(userPrompt));

            // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：摘要 LLM maxToken 与 computeSummaryBudget 的 null 兜底保持一致，避免配置缺失时 NPE 被误判为摘要失败；代码来源：AI生成
            ChatOptions options = DashScopeChatOptions.builder()
                    .withMaxToken(properties == null ? 800 : properties.getSummaryMaxTokens())
                    .build();

            ChatResponse response = chatModel.call(new Prompt(promptMessages, options));
            if (response != null && response.getResult() != null
                    && response.getResult().getOutput() != null) {
                String summary = response.getResult().getOutput().getText();
                if (summary != null && !summary.isBlank()) {
                    // 成功：保存摘要供下次迭代更新，清除冷却
                    previousSummaries.put(conversationId, summary);
                    clearSummaryCooldown(conversationId);
                    return summary;
                }
            }
            log.warn("[ConversationWindow] LLM 摘要返回空结果, conv={}", conversationId);
            setSummaryCooldown(conversationId);
            return null;

        } catch (Exception e) {
            log.warn("[ConversationWindow] LLM 摘要生成失败（进入 {} 秒冷却）: {}, conv={}",
                    SUMMARY_COOLDOWN_MS / 1000, e.getMessage(), conversationId);
            setSummaryCooldown(conversationId);
            return null;
        }
    }

    // ==================== 消息序列化（智能截断） ====================

    /**
     * 将消息列表序列化为摘要 LLM 可消化的文本格式。
     * 长内容做 head+tail 截断，比简单截断保留更多信息。
     */
    // 修改人:祝奔；时间：2026-12-03T09:59:56.890Z；修改原因/内容：摘要序列化显式提取工具响应正文和工具调用参数，避免 summary LLM 只看到空的 [TOOL RESULT]；代码来源：AI生成
    private String serializeForSummary(List<Message> messages) {
        StringBuilder sb = new StringBuilder();
        for (Message msg : messages) {
            String role = switch (msg) {
                case UserMessage ignored -> "[USER]";
                case SystemMessage ignored -> "[SYSTEM]";
                case AssistantMessage ignored -> "[ASSISTANT]";
                case ToolResponseMessage ignored -> "[TOOL RESULT]";
                default -> "[OTHER]";
            };

            String text = extractSummaryText(msg);
            if (text != null && text.length() > CONTENT_MAX) {
                String marker = "\n...[truncated " + text.length() + " chars; "
                        + StructuredTruncator.FIDELITY_NOTE + "]...\n";
                text = StructuredTruncator.truncate(text, CONTENT_HEAD, CONTENT_TAIL, marker);
            }

            sb.append(role).append(": ").append(text != null ? text : "").append("\n\n");
        }
        return sb.toString();
    }

    /** Extract provider-visible text for the summary LLM, including tool bodies. */
    private static String extractSummaryText(Message msg) {
        if (msg == null) {
            return "";
        }
        if (msg instanceof ToolResponseMessage toolResponse) {
            if (toolResponse.getResponses() == null || toolResponse.getResponses().isEmpty()) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (ToolResponseMessage.ToolResponse r : toolResponse.getResponses()) {
                if (r == null) {
                    continue;
                }
                String name = (r.name() == null || r.name().isBlank()) ? "tool" : r.name();
                sb.append('[').append(name).append("] ")
                        .append(r.responseData() == null ? "" : r.responseData())
                        .append('\n');
            }
            return sb.toString().stripTrailing();
        }
        if (msg instanceof AssistantMessage assistant
                && assistant.getToolCalls() != null && !assistant.getToolCalls().isEmpty()) {
            StringBuilder sb = new StringBuilder();
            String text = assistant.getText();
            if (text != null) {
                sb.append(text);
            }
            for (AssistantMessage.ToolCall call : assistant.getToolCalls()) {
                if (call == null) {
                    continue;
                }
                sb.append("\n[tool_call ").append(call.name())
                        .append(" id=").append(call.id()).append("] ")
                        .append(call.arguments() == null ? "" : call.arguments());
            }
            return sb.toString();
        }
        String text = msg.getText();
        return text == null ? "" : text;
    }

    // ==================== 辅助方法 ====================

    /**
     * 二次裁剪：优先移除保留尾部中最旧的非压缩产物消息。
     */
    private List<Message> trimToFit(List<Message> messages, int budget) {
        return trimToFit(messages, budget, new TokenCounts());
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：二次裁剪保护摘要与锚点，避免按头部删除把刚生成的摘要丢掉；代码来源：AI生成
    private List<Message> trimToFit(List<Message> messages, int budget, TokenCounts counts) {
        // 修改人:祝奔；时间：2026-12-03T09:59:56.890Z；修改原因/内容：二次裁剪按 provider 可见 token 计算，包含工具响应正文与工具调用参数；代码来源：AI生成
        List<Message> result = new ArrayList<>(messages);
        int totalTokens = counts.of(result);
        int removed = 0;

        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：二次裁剪同样先收缩冗长摘要，再删除最新尾部消息；代码来源：AI生成
        totalTokens = shrinkArtifactsToFloor(result, budget, counts);

        while (totalTokens > budget && result.size() > 2) {
            int victim = -1;
            for (int i = 0; i < result.size(); i++) {
                if (!isCompactionArtifact(result.get(i))) {
                    victim = i;
                    break;
                }
            }
            if (victim < 0) {
                break;
            }
            result.remove(victim);
            ToolPairSanitizer.removeOrphans(result);
            totalTokens = counts.of(result);
            removed++;
        }

        if (removed > 0) {
            log.info("[ConversationWindow] 二次裁剪移除 {} 条消息, 最终 {} tokens", removed, totalTokens);
        }
        return result;
    }

    // ==================== PTL 紧急压缩 ====================

    /**
     * Structured PTL (Prompt Too Long) recovery — reuses the full
     * {@link #compactMessages} pipeline (pair-safe boundary, soft/hard
     * trim, MemoryProvider hook, LLM summary, anchor of the first user
     * goal) under a forced-tight history budget so the retry actually fits.
     * <p>
     * Differences vs the {@link #compactForRetry(List)} fallback:
     * <ul>
     *   <li>Preserves the original user goal via anchor instead of dropping
     *       it with the head — long tasks lose context every PTL otherwise.</li>
     *   <li>Pair-safe cuts, so the retry doesn't break a
     *       {@code AssistantMessage.tool_calls} / {@code ToolResponseMessage}
     *       cluster and 400 the provider a second time.</li>
     *   <li>Runs through summary generation so semantic continuity (user
     *       preferences, completed steps) survives the trim.</li>
     *   <li>Tags the persisted boundary row with
     *       {@code trigger=prompt_too_long} so the summary is retrievable
     *       via the same {@code mate_conversation_summary} schema as a
     *       normal token-threshold compaction.</li>
     * </ul>
     * <p>
     * A 60s cooldown ({@link #PTL_FORCE_LLM_COOLDOWN_MS}) downgrades the
     * second-and-subsequent PTL hit on one conversation to tail-only, so
     * a model stuck in a tool-call retry loop can't drag the summary LLM
     * along with it.
     *
     * @param messages       Current history that overflowed the model window.
     * @param chatModel      Used for the summary generation step.
     * @param conversationId Cooldown / cache key.
     * @param agentId        Drives the {@code MemoryProvider.onPreCompress}
     *                       hook. Nullable — the hook is a no-op when null.
     * @return Compacted history with summary + anchor + tail, or the
     *         {@link #compactForRetry(List)} tail-only fallback when the
     *         cooldown is active or the structured pass produces no
     *         reduction. {@code null} when the input is too small to
     *         compact (matches the legacy contract).
     */
    public List<Message> compactForRetry(List<Message> messages,
                                          ChatModel chatModel,
                                          String conversationId,
                                          Long agentId) {
        return compactForRetry(messages, chatModel, conversationId, agentId, null);
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：PTL 压缩透传 workspace 路径，避免 spill 落到临时目录而不是 agent 工作区；代码来源：AI生成
    public List<Message> compactForRetry(List<Message> messages,
                                          ChatModel chatModel,
                                          String conversationId,
                                          Long agentId,
                                          String workspaceBasePath) {
        if (messages == null || messages.size() <= 2) {
            return null;
        }

        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：PTL 入口同样归一化会话 ID，避免冷却 Map 收到 null 键；代码来源：AI生成
        conversationId = normalizeConversationId(conversationId);
        // Sweep the cooldown map on every PTL entry. The summaryCache sweep
        // already covers normal-compaction traffic via fitToWindow; without
        // this call here, a conversation that only ever hits PTL never
        // releases its ptlForceCompactAt entry.
        evictExpiredEntries();

        // Race-safe claim: compute is atomic per key, so two concurrent
        // PTL hits on the same conv can't both pass the cooldown check.
        // The {@code claimed} flag is set inside the atomic block so we can
        // distinguish "this call's stamp won" from "previous call's stamp
        // happened to equal our now" (Windows clock has 15 ms granularity —
        // identity-on-timestamp would misfire for back-to-back invocations).
        long now = System.currentTimeMillis();
        final boolean[] claimed = {false};
        ptlForceCompactAt.compute(conversationId, (k, prev) -> {
            if (prev != null && now - prev < PTL_FORCE_LLM_COOLDOWN_MS) {
                claimed[0] = false;
                return prev;
            }
            claimed[0] = true;
            return now;
        });
        if (!claimed[0]) {
            long prevStamp = ptlForceCompactAt.getOrDefault(conversationId, now);
            long remainingMs = Math.max(0L, PTL_FORCE_LLM_COOLDOWN_MS - (now - prevStamp));
            log.warn("[ConversationWindow] PTL cooldown active for conv={} (remaining {} ms), falling back to tail-only",
                    conversationId, remainingMs);
            broadcastCompactStatus(conversationId, "ptl_cooldown_skipped", Map.of(
                    "trigger", "prompt_too_long",
                    "cooldownRemainingMs", remainingMs));
            return compactForRetry(messages);
        }

        // 修改人:祝奔；时间：2026-12-03T09:59:56.890Z；修改原因/内容：PTL 强制压缩按 provider 可见 token 判定是否真正减小；代码来源：AI生成
        int currentTokens = TokenEstimator.estimatePromptTokens(messages);
        // Force the history budget into the bottom quartile of current size
        // — but never under 2k so the post-trim window still has room for
        // summary + anchor + a couple of recent turns. Tail budget is one
        // quarter of that so the recent window doesn't dominate.
        int forcedBudget = Math.max(2000, currentTokens / 4);
        int forcedTailBudget = forcedBudget / 4;

        log.warn("[ConversationWindow] PTL forced compaction: messages={}, currentTokens={}, forcedBudget={}, forcedTail={}",
                messages.size(), currentTokens, forcedBudget, forcedTailBudget);

        // Note: no separate "ptl_start" broadcast — the inner compactMessages
        // call broadcasts "start" with trigger="prompt_too_long" in its
        // payload, which is sufficient differentiation for the frontend
        // (one event per compaction, with the trigger field carrying the
        // semantic distinction).

        // Spill count is the manager's private view of toolResultStorage —
        // computed inside the manager so callers don't need to touch the
        // storage SPI.
        long spillsAtEntry = (toolResultStorage != null) ? toolResultStorage.getSpillCount() : 0L;

        List<Message> compacted = compactMessages(messages, forcedBudget, forcedTailBudget,
                chatModel, conversationId, agentId, currentTokens, spillsAtEntry,
                "prompt_too_long", workspaceBasePath);

        if (compacted == messages || TokenEstimator.estimatePromptTokens(compacted) >= currentTokens) {
            log.warn("[ConversationWindow] PTL structured compaction had no effect for conv={}, falling back to tail-only",
                    conversationId);
            return compactForRetry(messages);
        }
        return compacted;
    }

    /**
     * PTL (Prompt Too Long) 恢复用的紧急压缩。
     * 不调用 LLM 摘要，直接丢弃较旧消息，只保留最近 4 条。
     */
    public List<Message> compactForRetry(List<Message> messages) {
        if (messages == null || messages.size() <= 2) {
            return null;
        }

        int preserveCount = Math.min(4, messages.size());
        int splitPoint = messages.size() - preserveCount;

        if (splitPoint <= 0) {
            return null;
        }

        List<Message> recentMessages = new ArrayList<>(messages.subList(splitPoint, messages.size()));
        log.info("[ConversationWindow] PTL 紧急压缩: {} -> {} 条消息 (丢弃 {} 条旧消息)",
                messages.size(), recentMessages.size(), splitPoint);
        return recentMessages;
    }

    // ==================== 冷却机制 ====================

    private boolean isInSummaryCooldown(String conversationId) {
        Long until = summaryCooldownUntil.get(conversationId);
        return until != null && System.currentTimeMillis() < until;
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：冷却状态变化时刷新访问时间，使其纳入统一过期清理；代码来源：AI生成
    private void setSummaryCooldown(String conversationId) {
        summaryCooldownUntil.put(conversationId, System.currentTimeMillis() + SUMMARY_COOLDOWN_MS);
        touchSummaryState(conversationId);
    }

    private void clearSummaryCooldown(String conversationId) {
        summaryCooldownUntil.remove(conversationId);
        touchSummaryState(conversationId);
    }

    // ==================== 缓存管理 ====================

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：摘要相关状态 map 增加统一 TTL 清理，避免长期运行无界增长；代码来源：AI生成
    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：增加容量上限清理，且不删除固定条带锁，避免锁对象在持有期间被替换；代码来源：AI生成
    private void evictExpiredEntries() {
        summaryCache.entrySet().removeIf(entry -> entry.getValue().isExpired(CACHE_TTL_MS));
        long ptlCutoff = System.currentTimeMillis() - PTL_FORCE_LLM_COOLDOWN_MS;
        ptlForceCompactAt.entrySet().removeIf(entry -> entry.getValue() < ptlCutoff);

        long stateCutoff = System.currentTimeMillis() - CACHE_TTL_MS;
        Set<String> expired = new java.util.HashSet<>();
        summaryStateTouchedAt.forEach((key, touched) -> {
            if (touched < stateCutoff) expired.add(key);
        });
        for (String key : expired) {
            removeSummaryState(key);
        }

        // TTL 尚未到期但会话数超限时，按最近访问时间淘汰最旧的条目。
        int overflow = summaryStateTouchedAt.size() - MAX_SUMMARY_STATE_CONVERSATIONS;
        if (overflow > 0) {
            summaryStateTouchedAt.entrySet().stream()
                    .sorted(java.util.Map.Entry.comparingByValue())
                    .limit(overflow)
                    .map(java.util.Map.Entry::getKey)
                    .toList()
                    .forEach(this::removeSummaryState);
        }
    }

    record CachedSummary(String summary, long createdAt) {
        boolean isExpired(long ttlMs) {
            return System.currentTimeMillis() - createdAt > ttlMs;
        }
    }
}
