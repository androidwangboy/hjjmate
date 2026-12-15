package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步定义节点执行结果与分支 handle；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:24:55.891Z；修改原因/内容：第9步增加子图执行记录通道，供迭代节点回传每项轨迹；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：新增 PAUSED 状态与暂停请求，支持人工审批节点挂起运行；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** 节点执行结果；selectedHandle 用于分支节点与 fail-branch 路由；PAUSED 携带人工审批暂停请求。 */
public record DifyNodeResult(
        Status status,
        ObjectNode outputs,
        String selectedHandle,
        String errorMessage,
        String errorType,
        java.util.List<DifyNodeExecutionRecord> childRecords,
        DifyPauseRequest pauseRequest) {

    public enum Status {
        SUCCEEDED,
        FAILED,
        SKIPPED,
        // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批等待态，运行挂起而非失败；代码来源：AI生成
        PAUSED
    }

    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：保留 5/6 参构造兼容既有节点，新增 paused 工厂；代码来源：AI生成
    public DifyNodeResult(Status status, ObjectNode outputs, String selectedHandle,
                          String errorMessage, String errorType) {
        this(status, outputs, selectedHandle, errorMessage, errorType, java.util.List.of(), null);
    }

    public DifyNodeResult(Status status, ObjectNode outputs, String selectedHandle,
                          String errorMessage, String errorType,
                          java.util.List<DifyNodeExecutionRecord> childRecords) {
        this(status, outputs, selectedHandle, errorMessage, errorType, childRecords, null);
    }

    public static DifyNodeResult success(ObjectNode outputs) {
        return new DifyNodeResult(Status.SUCCEEDED, outputs, null, null, null, java.util.List.of(), null);
    }

    public static DifyNodeResult success(ObjectNode outputs, String selectedHandle) {
        return new DifyNodeResult(Status.SUCCEEDED, outputs, selectedHandle, null, null, java.util.List.of(), null);
    }

    public static DifyNodeResult failed(String message, String errorType) {
        return new DifyNodeResult(Status.FAILED, null, null, message, errorType, java.util.List.of(), null);
    }

    public static DifyNodeResult skipped() {
        return new DifyNodeResult(Status.SKIPPED, null, null, null, null, java.util.List.of(), null);
    }

    /** 暂停运行，等待人工审批；outputs 为待审产物，pauseRequest 携带结算所需元数据。 */
    public static DifyNodeResult paused(ObjectNode outputs, DifyPauseRequest pauseRequest) {
        return new DifyNodeResult(Status.PAUSED, outputs, null, null, null, java.util.List.of(), pauseRequest);
    }

    public JsonNode outputValue(String key) {
        return outputs == null ? null : outputs.get(key);
    }
}
