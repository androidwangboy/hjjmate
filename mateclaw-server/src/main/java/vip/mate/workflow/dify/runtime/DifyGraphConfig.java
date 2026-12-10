package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步定义图引擎运行配置；代码来源：AI生成

/** 并行度、重试等待上限与调度步数上限。 */
public record DifyGraphConfig(int parallelism, long retryIntervalCapMs, int maxSteps) {

    public static DifyGraphConfig defaults() {
        return new DifyGraphConfig(4, 0L, 10_000);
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
    }
}
