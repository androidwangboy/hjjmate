package vip.mate.workflow.dify.dto;

// 修改人:祝奔；时间：2026-12-09T01:42:38.956Z；修改原因/内容：第1步定义 Dify DSL 导入诊断统一格式，不支持节点必须显式报错不得静默降级；代码来源：AI生成

import java.util.Objects;

/**
 * Dify DSL 导入诊断条目。
 * <p>
 * 统一输出格式：{@code [CODE] node=<nodeId> title=<nodeTitle> type=<nodeType> field=<field> - message}。
 * 首版遇到不支持节点（tool、knowledge-retrieval、loop 等）时，由导入器生成 ERROR
 * 级诊断并终止编译，避免静默降级后在运行期产生难以定位的行为差异。
 */
// 修改人:祝奔；时间：2026-12-17T04:46:41.455Z；修改原因/内容：诊断条目新增 nodeTitle 字段，便于识别诊断所属节点的可读标题；代码来源：AI生成
public record DifyImportDiagnostic(
        Severity severity,
        String code,
        String nodeId,
        String nodeType,
        String field,
        String message,
        String nodeTitle) {

    public enum Severity {
        ERROR,
        WARNING
    }

    public static final String UNSUPPORTED_NODE = "DIFY_UNSUPPORTED_NODE";
    public static final String UNSUPPORTED_DSL_VERSION = "DIFY_UNSUPPORTED_DSL_VERSION";
    public static final String MODEL_MAPPING_MISSING = "DIFY_MODEL_MAPPING_MISSING";
    // 修改人:祝奔；时间：2026-12-16T02:22:33.423Z；修改原因/内容：新增 MCP tool 转译诊断码，提示连接未匹配需手动补选；代码来源：AI生成
    public static final String MCP_TOOL_MAPPING_MISSING = "DIFY_MCP_TOOL_MAPPING_MISSING";
    public static final String UNKNOWN_VARIABLE = "DIFY_UNKNOWN_VARIABLE";
    public static final String INVALID_SCHEMA = "DIFY_INVALID_SCHEMA";
    // 修改人:祝奔；时间：2026-12-25T01:45:09.264Z；修改原因/内容：新增专家-工作流循环调用编译诊断码；代码来源：AI生成
    public static final String DIFY_WORKFLOW_CYCLE = "DIFY_WORKFLOW_CYCLE";

    public DifyImportDiagnostic {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
    }

    // 修改人:祝奔；时间：2026-12-17T04:46:41.455Z；修改原因/内容：保留原六参构造以兼容现有调用方，nodeTitle 缺省为 null；代码来源：AI生成
    public DifyImportDiagnostic(Severity severity, String code, String nodeId, String nodeType,
                                String field, String message) {
        this(severity, code, nodeId, nodeType, field, message, null);
    }

    // 修改人:祝奔；时间：2026-12-17T04:46:41.455Z；修改原因/内容：新增带节点标题的副本方法，供编译阶段按 nodeId 回填标题；代码来源：AI生成
    public DifyImportDiagnostic withNodeTitle(String title) {
        return new DifyImportDiagnostic(severity, code, nodeId, nodeType, field, message, title);
    }

    /** 不支持节点的固定报错格式，供导入器与测试共用。 */
    public static DifyImportDiagnostic unsupportedNode(String nodeId, String nodeType) {
        return new DifyImportDiagnostic(
                Severity.ERROR,
                UNSUPPORTED_NODE,
                nodeId,
                nodeType,
                "data.type",
                "节点类型 " + nodeType + " 不在首版支持范围，导入已终止");
    }

    /** DSL 版本超出 0.3.1–0.6.0 兼容区间时的报错。 */
    public static DifyImportDiagnostic unsupportedVersion(String version) {
        return new DifyImportDiagnostic(
                Severity.ERROR,
                UNSUPPORTED_DSL_VERSION,
                null,
                null,
                "version",
                "DSL 版本 " + version + " 超出兼容范围 0.3.1–0.6.0");
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder().append('[').append(code).append(']');
        if (nodeId != null && !nodeId.isBlank()) {
            sb.append(" node=").append(nodeId);
        }
        // 修改人:祝奔；时间：2026-12-17T04:46:41.455Z；修改原因/内容：诊断文本输出增加节点标题，便于日志与发布失败提示定位；代码来源：AI生成
        if (nodeTitle != null && !nodeTitle.isBlank()) {
            sb.append(" title=").append(nodeTitle);
        }
        if (nodeType != null && !nodeType.isBlank()) {
            sb.append(" type=").append(nodeType);
        }
        if (field != null && !field.isBlank()) {
            sb.append(" field=").append(field);
        }
        return sb.append(" - ").append(message).toString();
    }
}
