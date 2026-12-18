package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步定义图引擎运行配置；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-17T10:04:04.290Z；修改原因/内容：R3/R4 增加端到端墙钟超时、重试次数上限与最小间隔、迭代条目上限与单项超时，保留旧三参构造器兼容既有调用；代码来源：AI生成

import java.time.Duration;

/**
 * 并行度、重试等待上限、调度步数上限，以及端到端墙钟超时与迭代/重试安全边界。
 */
public record DifyGraphConfig(int parallelism, long retryIntervalCapMs, int maxSteps,
                              long maxRunWallClockMs, int maxRetries, long minRetryIntervalMs,
                              int maxIterationItems, long iterationTimeoutMs) {

    // 修改人:祝奔；时间：2026-12-17T10:04:04.290Z；修改原因/内容：为新增安全边界给出保守默认值，避免长链跑数小时与超大迭代打爆资源；代码来源：AI生成
    public static final long DEFAULT_MAX_RUN_WALL_CLOCK_MS = Duration.ofMinutes(30).toMillis();
    public static final int DEFAULT_MAX_RETRIES = 5;
    public static final long DEFAULT_MIN_RETRY_INTERVAL_MS = 100L;
    // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：重试退避上限，避免指数退避无限增长拖长运行；代码来源：AI生成
    public static final long DEFAULT_MAX_RETRY_BACKOFF_MS = 30_000L;
    public static final int DEFAULT_MAX_ITERATION_ITEMS = 1000;
    public static final long DEFAULT_ITERATION_TIMEOUT_MS = Duration.ofMinutes(10).toMillis();

    /** 兼容旧调用方：仅指定并行度/重试等待上限/调度步数，其余采用安全默认值。 */
    public DifyGraphConfig(int parallelism, long retryIntervalCapMs, int maxSteps) {
        this(parallelism, retryIntervalCapMs, maxSteps,
                DEFAULT_MAX_RUN_WALL_CLOCK_MS, DEFAULT_MAX_RETRIES, DEFAULT_MIN_RETRY_INTERVAL_MS,
                DEFAULT_MAX_ITERATION_ITEMS, DEFAULT_ITERATION_TIMEOUT_MS);
    }

    public static DifyGraphConfig defaults() {
        return new DifyGraphConfig(4, 0L, 10_000,
                DEFAULT_MAX_RUN_WALL_CLOCK_MS, DEFAULT_MAX_RETRIES, DEFAULT_MIN_RETRY_INTERVAL_MS,
                DEFAULT_MAX_ITERATION_ITEMS, DEFAULT_ITERATION_TIMEOUT_MS);
    }

    public DifyGraphConfig {
        if (parallelism < 1) {
            parallelism = 1;
        }
        if (retryIntervalCapMs < 0) {
            retryIntervalCapMs = 0;
        }
        if (maxSteps < 1) {
            maxSteps = 1;
        }
        // 修改人:祝奔；时间：2026-12-17T10:04:04.290Z；修改原因/内容：非法安全边界回退到默认值，避免 0/负值关闭保护；代码来源：AI生成
        if (maxRunWallClockMs < 1) {
            maxRunWallClockMs = DEFAULT_MAX_RUN_WALL_CLOCK_MS;
        }
        if (maxRetries < 0) {
            maxRetries = DEFAULT_MAX_RETRIES;
        }
        if (minRetryIntervalMs < 0) {
            minRetryIntervalMs = DEFAULT_MIN_RETRY_INTERVAL_MS;
        }
        if (maxIterationItems < 1) {
            maxIterationItems = DEFAULT_MAX_ITERATION_ITEMS;
        }
        if (iterationTimeoutMs < 1) {
            iterationTimeoutMs = DEFAULT_ITERATION_TIMEOUT_MS;
        }
    }
}
