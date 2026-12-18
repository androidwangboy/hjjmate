package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：集中定义 Dify 运行与节点状态常量，新增人工审批等待态；代码来源：AI生成

/** Dify 运行/节点状态常量，避免各处字符串字面量漂移。 */
public final class DifyRunStates {

    public static final String RUNNING = "RUNNING";
    public static final String COMPLETED = "COMPLETED";
    public static final String FAILED = "FAILED";
    public static final String ABORTED = "ABORTED";
    /** 人工审批等待态：运行未结束，等待审批人通过或驳回。 */
    public static final String WAITING_APPROVAL = "WAITING_APPROVAL";

    public static final String SUCCEEDED = "SUCCEEDED";
    public static final String SKIPPED = "SKIPPED";
    public static final String EXCEPTION = "EXCEPTION";

    /** 暂停行状态。 */
    public static final String PAUSE_PENDING = "PENDING";
    // 修改人:祝奔；时间：2026-12-17T10:20:08.505Z；修改原因/内容：R5 新增决策已落库但续跑进行中的中间态与失败态，支撑审批可重入与可靠投递；代码来源：AI生成
    public static final String PAUSE_RESUMING = "RESUMING";
    public static final String PAUSE_APPROVED = "APPROVED";
    public static final String PAUSE_REJECTED = "REJECTED";
    public static final String PAUSE_CANCELLED = "CANCELLED";
    public static final String PAUSE_FAILED = "FAILED";

    /** 人工审批节点输出分支 handle。 */
    public static final String HANDLE_APPROVE = "approve";
    public static final String HANDLE_REJECT = "reject";

    private DifyRunStates() {
    }
}
