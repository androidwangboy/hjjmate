package vip.mate.workflow.dify.dto;

// 修改人:祝奔；时间：2026-12-09T02:06:19.635Z；修改原因/内容：第3步定义 DSL 导入结果，携带归一化图 JSON 与诊断列表；代码来源：AI生成

import java.util.List;

/**
 * Dify DSL 导入结果。即使存在 ERROR 诊断也返回归一化图，方便前端一次性展示全部问题；
 * 调用方通过 {@link #ok()} 决定是否允许发布。
 */
public record DifyImportResult(
        String graphJson,
        String appName,
        String mode,
        String importedVersion,
        String normalizedVersion,
        List<DifyImportDiagnostic> diagnostics) {

    public boolean ok() {
        return diagnostics.stream().noneMatch(d -> d.severity() == DifyImportDiagnostic.Severity.ERROR);
    }

    public List<DifyImportDiagnostic> errors() {
        return diagnostics.stream()
                .filter(d -> d.severity() == DifyImportDiagnostic.Severity.ERROR)
                .toList();
    }

    public List<DifyImportDiagnostic> warnings() {
        return diagnostics.stream()
                .filter(d -> d.severity() == DifyImportDiagnostic.Severity.WARNING)
                .toList();
    }
}
