package vip.mate.workflow.dify.runtime.nodes;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步实现 http-request 节点，含 SSRF 防护与响应体限制；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import vip.mate.workflow.dify.runtime.DifyHttpPort;
import vip.mate.workflow.dify.runtime.DifyNode;
import vip.mate.workflow.dify.runtime.DifyNodeContext;
import vip.mate.workflow.dify.runtime.DifyNodeExecutionType;
import vip.mate.workflow.dify.runtime.DifyNodeResult;
import vip.mate.workflow.dify.runtime.ObjectMapperHolder;

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/** http-request 节点：渲染 URL/头/参数/请求体，经 DifyHttpPort 发出并收集响应。 */
public class HttpRequestNode implements DifyNode {

    private static final long DEFAULT_CONNECT_MS = 5_000;
    private static final long DEFAULT_READ_MS = 10_000;
    private static final int DEFAULT_MAX_BYTES = 1_048_576;

    private final DifyHttpPort httpPort;

    public HttpRequestNode(DifyHttpPort httpPort) {
        this.httpPort = httpPort;
    }

    @Override public String type() { return "http-request"; }
    @Override public DifyNodeExecutionType executionType() { return DifyNodeExecutionType.EXECUTABLE; }

    @Override
    public DifyNodeResult execute(DifyNodeContext context) {
        String url = context.variablePool().renderTemplate(context.nodeData().path("url").asText(""));
        Map<String, String> headers = renderMap(context, context.nodeData().path("headers").asText("{}"));
        Map<String, String> params = renderMap(context, context.nodeData().path("params").asText("{}"));
        if (!params.isEmpty()) {
            StringBuilder query = new StringBuilder();
            params.forEach((key, value) -> query.append(query.length() == 0 ? '?' : '&')
                    .append(key).append('=').append(value));
            url += query;
        }
        applyAuthorization(context, headers);

        String body = renderBody(context);
        JsonNode timeout = context.nodeData().path("timeout");

        DifyHttpPort.Response response;
        try {
            response = httpPort.execute(new DifyHttpPort.Request(
                    context.nodeData().path("method").asText("GET"),
                    url,
                    headers,
                    body,
                    timeout.path("connect").asLong(DEFAULT_CONNECT_MS),
                    timeout.path("read").asLong(DEFAULT_READ_MS),
                    DEFAULT_MAX_BYTES));
        } catch (Exception e) {
            return DifyNodeResult.failed("HTTP 请求失败: " + e.getMessage(), "HttpRequestError");
        }

        ObjectNode outputs = context.variablePool().objectNode();
        outputs.put("status_code", response.status());
        outputs.put("body", response.body());
        outputs.put("headers", String.join("\n", response.headers().entrySet().stream()
                .map(entry -> entry.getKey() + ": " + entry.getValue()).toList()));
        try {
            JsonNode json = ObjectMapperHolder.MAPPER.readTree(response.body());
            if (json.isObject()) {
                outputs.set("json", json);
            }
        } catch (Exception ignored) {
            // non-JSON response: only body/headers are exposed
        }
        return DifyNodeResult.success(outputs);
    }

    private void applyAuthorization(DifyNodeContext ctx, Map<String, String> headers) {
        JsonNode auth = ctx.nodeData().path("authorization");
        if (!"api-key".equals(auth.path("type").asText(""))) {
            return;
        }
        JsonNode config = auth.path("config");
        String apiKey = ctx.variablePool().renderTemplate(config.path("api_key").asText(""));
        switch (config.path("type").asText("")) {
            case "bearer" -> headers.put("Authorization", "Bearer " + apiKey);
            case "basic" -> headers.put("Authorization", "Basic "
                    + Base64.getEncoder().encodeToString(apiKey.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            case "custom" -> headers.put(config.path("header").asText("Authorization"), apiKey);
            default -> { }
        }
    }

    private String renderBody(DifyNodeContext ctx) {
        JsonNode body = ctx.nodeData().path("body");
        String type = body.path("type").asText("none");
        if ("json".equals(type) || "raw-text".equals(type)) {
            StringBuilder result = new StringBuilder();
            for (JsonNode item : body.path("data")) {
                result.append(ctx.variablePool().renderTemplate(item.path("value").asText("")));
            }
            return result.toString();
        }
        if ("x-www-form-urlencoded".equals(type) || "form-data".equals(type)) {
            StringBuilder result = new StringBuilder();
            for (JsonNode item : body.path("data")) {
                if (result.length() > 0) {
                    result.append('&');
                }
                result.append(item.path("key").asText(""))
                        .append('=')
                        .append(ctx.variablePool().renderTemplate(item.path("value").asText("")));
            }
            return result.toString();
        }
        return "";
    }

    private Map<String, String> renderMap(DifyNodeContext ctx, String json) {
        Map<String, String> result = new LinkedHashMap<>();
        try {
            JsonNode node = ObjectMapperHolder.MAPPER.readTree(json);
            if (node.isObject()) {
                node.fields().forEachRemaining(entry -> result.put(entry.getKey(),
                        ctx.variablePool().renderTemplate(entry.getValue().asText(""))));
            }
        } catch (Exception ignored) {
            // treat invalid header/params JSON as empty
        }
        return result;
    }
}
