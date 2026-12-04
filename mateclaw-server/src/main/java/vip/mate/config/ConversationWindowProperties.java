package vip.mate.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 会话历史上下文窗口管理配置
 *
 * @author MateClaw Team
 */
@Data
@ConfigurationProperties(prefix = "mate.agent.conversation.window")
public class ConversationWindowProperties {

    /** 全局默认最大输入 token（上下文窗口） */
    private int defaultMaxInputTokens = 128000;

    /** 历史 token 占比达此阈值触发压缩（0-1） */
    private double compactTriggerRatio = 0.75;

    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：把压缩后目标占比默认值降到触发阈值以下，使该配置真正生效；代码来源：AI生成
    /**
     * Post-compaction target as a share of the effective window. Must stay
     * strictly below {@link #compactTriggerRatio} — values at or above the
     * trigger ratio are ignored (with a warning) because they cannot leave
     * the headroom the next reasoning step needs.
     */
    private double postCompactionTargetRatio = 0.70;

    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：新增运行时非历史前缀预留配置，修复窗口预算漏算 RuntimeContext/wiki/技能目录/进度账本等不可裁剪注入；代码来源：AI生成
    /** Runtime non-history prefix reserve as a share of the effective window. */
    private double nonHistoryPrefixReserveRatio = 0.05;
    /** Lower bound for the runtime prefix reserve (tokens). */
    private int nonHistoryPrefixReserveMinTokens = 256;
    /** Upper bound for the runtime prefix reserve (tokens). */
    private int nonHistoryPrefixReserveMaxTokens = 4_000;

    /** Safety reserve as a share of the effective window, clamped to the min/max below. */
    private double safetyReserveRatio = 0.05;
    private int safetyReserveMinTokens = 256;
    private int safetyReserveMaxTokens = 6400;

    /** 压缩后保留最近 N 轮对话（user+assistant 算一轮） */
    private int preserveRecentPairs = 5;

    /** 摘要自身最大 token 数（仅作 LLM maxToken 参数上限，实际预算由动态计算） */
    private int summaryMaxTokens = 800;

    // ==================== 动态压缩配置 ====================

    /** 尾部保护的最小消息数（即使 token 预算用完也至少保留这么多） */
    private int protectLastMinMessages = 10;

    /** 摘要 token 预算占被压缩内容的比例 (0-1)。被压缩内容越多，摘要越长。 */
    private double summaryBudgetRatio = 0.20;

    /** 摘要 token 预算上限（字数，非 token） */
    private int summaryBudgetCeiling = 3000;

    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：明确摘要预算下限为 token 且受被压缩内容规模约束；代码来源：AI生成
    /** Summary budget floor in tokens; effectively capped by the compressed content size. */
    private int summaryBudgetFloor = 500;

    /**
     * Minimum prefix size (in messages) the pair-safe boundary must leave
     * before compaction is allowed to run. After enforcing tool-call/response
     * pair integrity the boundary may collapse so far forward that only a
     * handful of messages remain in the prefix — at that point the
     * compaction cost (a structured-summary LLM call) outweighs any token
     * savings, and we may as well skip this turn.
     *
     * <p>Default 2 means "at least two old messages worth condensing".
     * Set to 0 to always attempt compaction whenever a pair-safe cut exists.
     */
    private int pairSafeMinPrefixToCompact = 2;

    /**
     * After compaction, re-inject the first user message of the compressed
     * prefix so the original goal stays anchored in the prompt even when a
     * long task has paged through dozens of turns. Without an anchor the
     * structured summary alone can drift, and the model may forget what was
     * being asked. Injected as a {@link org.springframework.ai.chat.messages.UserMessage}
     * (never SystemMessage) so historical user input cannot be promoted to a
     * system-level instruction.
     */
    private boolean firstUserAnchorEnabled = true;

    /**
     * Maximum tokens the anchor body is allowed to consume in the prompt.
     * The first user message is often short ("write me a CLI tool that…"),
     * but power users sometimes paste multi-KB specs. When the body fits
     * the budget it stays verbatim; when it is up to 3× over, it is
     * head+tail truncated to this budget; when it is more than 3× over,
     * it degrades to a 200-char pointer line so the model still knows the
     * original goal existed without blowing prompt-cache or summary budget.
     */
    private int firstUserAnchorMaxTokens = 400;

    // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段三 C——skill 正文 pin 预算，避免单个大 SKILL.md 无限占用可见历史；代码来源：AI生成
    /**
     * Maximum number of load_skill tool responses pinned verbatim across the
     * visible history. Newest responses win; older ones are spilled to disk
     * with a recoverable path and re-loadable placeholder.
     */
    private int skillPinMaxCount = 3;

    /**
     * Total character budget for pinned SKILL.md bodies. A single response
     * larger than this budget is never pinned inline — it is spilled to disk
     * instead, so a 50KB+ skill cannot defeat compaction by itself.
     */
    private int skillPinMaxChars = 24_000;
}
