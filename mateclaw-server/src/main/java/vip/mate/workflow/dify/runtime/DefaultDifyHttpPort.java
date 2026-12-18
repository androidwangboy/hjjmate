package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:59:28.694Z；修改原因/内容：第7步实现 HTTP 端口：SSRF 防护、超时、响应大小限制；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:05:44.418Z；修改原因/内容：修正响应字节上限的 long 到 int 转换；代码来源：AI生成

import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 带 SSRF 防护的默认 HTTP 实现：仅 http/https，默认拒绝私网/回环/链路本地地址。 */
@Component
public class DefaultDifyHttpPort implements DifyHttpPort {

    private final Set<String> allowedHosts;

    public DefaultDifyHttpPort() {
        this(Set.of());
    }

    public DefaultDifyHttpPort(Set<String> allowedHosts) {
        this.allowedHosts = allowedHosts == null ? Set.of() : allowedHosts;
    }

    @Override
    public Response execute(Request request) {
        URI uri;
        try {
            uri = URI.create(request.url());
        } catch (Exception e) {
            throw new IllegalArgumentException("URL 格式非法: " + request.url(), e);
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw new IllegalArgumentException("仅允许 http/https 协议");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("URL 缺少主机名");
        }
        assertPublicHost(host);

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(Math.max(1, request.connectTimeoutMs())))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();

        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofMillis(Math.max(1, request.readTimeoutMs())));
        request.headers().forEach((key, value) -> {
            if (!isForbiddenHeader(key)) {
                builder.header(key, value);
            }
        });
        String method = request.method().toUpperCase(Locale.ROOT);
        HttpRequest.BodyPublisher publisher = "GET".equals(method) || "HEAD".equals(method)
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(request.body() == null ? "" : request.body());
        builder.method(method, publisher);

        try {
            HttpResponse<byte[]> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
            byte[] body = response.body();
            int limit = (int) Math.max(1, Math.min(request.maxResponseBytes(), Integer.MAX_VALUE));
            if (body.length > limit) {
                throw new IllegalStateException("响应体超过 " + limit + " 字节限制");
            }
            Map<String, String> headers = new LinkedHashMap<>();
            response.headers().map().forEach((key, values) -> {
                if (!values.isEmpty()) {
                    headers.put(key, values.get(0));
                }
            });
            return new Response(response.statusCode(), new String(body, java.nio.charset.StandardCharsets.UTF_8), headers);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("HTTP 请求被中断", e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("HTTP 请求失败: " + e.getMessage(), e);
        }
    }

    private void assertPublicHost(String host) {
        if (allowedHosts.contains(host)) {
            return;
        }
        if ("localhost".equalsIgnoreCase(host)) {
            throw new IllegalArgumentException("SSRF 防护：禁止访问 localhost");
        }
        try {
            for (InetAddress address : InetAddress.getAllByName(host)) {
                if (address.isLoopbackAddress() || address.isLinkLocalAddress()
                        || address.isSiteLocalAddress() || address.isAnyLocalAddress()) {
                    throw new IllegalArgumentException("SSRF 防护：禁止访问私网地址 " + host);
                }
            }
        } catch (java.net.UnknownHostException e) {
            throw new IllegalArgumentException("无法解析主机: " + host, e);
        }
    }

    private static boolean isForbiddenHeader(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "host", "connection", "content-length", "transfer-encoding", "upgrade" -> true;
            default -> false;
        };
    }
}
