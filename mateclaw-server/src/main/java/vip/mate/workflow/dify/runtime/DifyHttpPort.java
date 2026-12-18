package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步定义 HTTP 节点端口；代码来源：AI生成

import java.util.Map;

/** Dify http-request 节点的 HTTP 调用端口。 */
public interface DifyHttpPort {

    record Request(String method, String url, Map<String, String> headers, String body,
                   long connectTimeoutMs, long readTimeoutMs, long maxResponseBytes) {
    }

    record Response(int status, String body, Map<String, String> headers) {
    }

    Response execute(Request request);
}
