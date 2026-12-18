package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T03:17:54.448Z；修改原因/内容：第8步定义工具调用端口占位，首版不纳入实现；代码来源：AI生成

import java.util.Map;

/**
 * tool 节点二期适配端口。首版导入此类节点时直接报错，不注册节点实现。
 * 二期对接 Spring AI ToolCallback / MCP 体系，先内置工具、再工作区 MCP 工具。
 */
public interface DifyToolPort {

    record ToolRequest(String toolRef, Map<String, Object> parameters) {
    }

    record ToolResult(Object output) {
    }

    ToolResult invoke(ToolRequest request);
}
