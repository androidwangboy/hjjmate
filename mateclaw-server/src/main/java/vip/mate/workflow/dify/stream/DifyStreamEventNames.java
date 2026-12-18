package vip.mate.workflow.dify.stream;

// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：新增 Dify 工作流 SSE 事件名常量，对齐 /chat/stream 的前端事件协议；代码来源：AI生成

/** Dify 工作流 SSE 事件名，与前端 useStream 的事件名保持一致。 */
public final class DifyStreamEventNames {

    public static final String STREAM_STARTED = "stream_started";
    public static final String NODE_START = "node_start";
    public static final String NODE_COMPLETE = "node_complete";
    public static final String CONTENT_DELTA = "content_delta";
    public static final String THINKING_DELTA = "thinking_delta";
    public static final String MESSAGE_COMPLETE = "message_complete";
    public static final String DONE = "done";
    public static final String ERROR = "error";
    public static final String HEARTBEAT = "heartbeat";
    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：新增人工审批待办事件名；代码来源：AI生成
    public static final String APPROVAL_REQUIRED = "approval_required";

    private DifyStreamEventNames() {
    }
}
