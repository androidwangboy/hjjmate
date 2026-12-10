package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步定义节点执行结果与分支 handle；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:24:55.891Z；修改原因/内容：第9步增加子图执行记录通道，供迭代节点回传每项轨迹；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** 节点执行结果；selectedHandle 用于分支节点与 fail-branch 路由。 */
public record DifyNodeResult(
        Status status,
        ObjectNode outputs,
        String selectedHandle,
        String errorMessage,
        String errorType,
        java.util.List<DifyNodeExecutionRecord> childRecords) {

    public enum Status {
        SUCCEEDED,
        FAILED,
        SKIPPED
    }

    public DifyNodeResult(Status status, ObjectNode outputs, String selectedHandle,
                          String errorMessage, String errorType) {
        this(status, outputs, selectedHandle, errorMessage, errorType, java.util.List.of());
    }

    public static DifyNodeResult success(ObjectNode outputs) {
        return new DifyNodeResult(Status.SUCCEEDED, outputs, null, null, null, java.util.List.of());
    }

    public static DifyNodeResult success(ObjectNode outputs, String selectedHandle) {
        return new DifyNodeResult(Status.SUCCEEDED, outputs, selectedHandle, null, null, java.util.List.of());
    }

    public static DifyNodeResult failed(String message, String errorType) {
        return new DifyNodeResult(Status.FAILED, null, null, message, errorType, java.util.List.of());
    }

    public static DifyNodeResult skipped() {
        return new DifyNodeResult(Status.SKIPPED, null, null, null, null, java.util.List.of());
    }

    public JsonNode outputValue(String key) {
        return outputs == null ? null : outputs.get(key);
    }
}
