package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步实现 Code 端口：复用 SkillScriptExecutionService，注入 wrapper 提取 main 返回值；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:05:44.418Z；修改原因/内容：修正 inputsJson 作用域编译错误；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:09:21.416Z；修改原因/内容：输入改为 base64 内嵌 wrapper，避免 shell 参数引号被改写；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vip.mate.skill.runtime.SkillScriptExecutionService;

import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * 安全边界：底层仅提供超时（默认 30s，上限 600s）、输出截断（5 万字节）、临时目录与敏感环境变量清洗；
 * 不具备网络/文件系统/内存隔离，调用方须确保仅 workspace 管理员可启用 code 节点。
 */
@Component
@RequiredArgsConstructor
public class DefaultDifyCodeExecutorPort implements DifyCodeExecutorPort {

    private static final String RESULT_MARKER = "__DIFY_RESULT__:";
    private static final String ERROR_MARKER = "__DIFY_ERROR__:";

    private final SkillScriptExecutionService executionService;
    private final ObjectMapper objectMapper;

    @Override
    public JsonNode execute(String language, String code, JsonNode inputs, long timeoutSeconds) {
        String normalized = language == null ? "" : language.toLowerCase();
        String runtimeLanguage;
        String wrapped;
        String inputsJson;
        try {
            inputsJson = Base64.getEncoder().encodeToString(
                    objectMapper.writeValueAsString(inputs == null ? objectMapper.createObjectNode() : inputs)
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if ("python3".equals(normalized) || "python".equals(normalized)) {
                runtimeLanguage = "python";
                wrapped = "import json, base64\n_inputs = json.loads(base64.b64decode('" + inputsJson
                        + "').decode('utf-8'))\n" + code
                        + "\ntry:\n    _result = main(**_inputs)\n"
                        + "    print('" + RESULT_MARKER + "' + json.dumps(_result, ensure_ascii=False))\n"
                        + "except Exception as _e:\n    print('" + ERROR_MARKER + "' + str(_e))\n";
            } else if ("javascript".equals(normalized) || "node".equals(normalized) || "js".equals(normalized)) {
                runtimeLanguage = "javascript";
                wrapped = "const _inputs = JSON.parse(Buffer.from('" + inputsJson
                        + "', 'base64').toString('utf8'));\n" + code
                        + "\ntry { const _result = main(...Object.values(_inputs)); "
                        + "console.log('" + RESULT_MARKER + "' + JSON.stringify(_result)); } "
                        + "catch (_e) { console.log('" + ERROR_MARKER + "' + _e.message); }\n";
            } else {
                throw new IllegalArgumentException("不支持的 code 语言: " + language);
            }
        } catch (Exception e) {
            throw new IllegalStateException("构造 Code wrapper 失败", e);
        }

        SkillScriptExecutionService.ScriptResult result = executionService.executeCode(
                runtimeLanguage, wrapped, null, List.of(), Map.of(), timeoutSeconds);
        if (!result.isSuccess()) {
            throw new IllegalStateException("Code 执行失败: " + result.getStderr());
        }
        for (String line : result.getStdout().split("\\R")) {
            if (line.startsWith(ERROR_MARKER)) {
                throw new IllegalStateException("Code 节点执行异常: " + line.substring(ERROR_MARKER.length()));
            }
            if (line.startsWith(RESULT_MARKER)) {
                try {
                    return objectMapper.readTree(line.substring(RESULT_MARKER.length()));
                } catch (Exception e) {
                    throw new IllegalStateException("Code 节点返回值不是合法 JSON", e);
                }
            }
        }
        throw new IllegalStateException("Code 节点未返回 " + RESULT_MARKER + " 标记: " + result.getStderr());
    }
}
