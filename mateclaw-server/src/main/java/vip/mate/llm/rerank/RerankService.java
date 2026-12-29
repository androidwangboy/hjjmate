package vip.mate.llm.rerank;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import vip.mate.exception.MateClawException;
import vip.mate.llm.chatmodel.ProviderGenerateKwargs;
import vip.mate.llm.model.ModelConfigEntity;
import vip.mate.llm.model.ModelProtocol;
import vip.mate.llm.model.ModelProviderEntity;
import vip.mate.llm.service.ModelProviderService;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * OpenAI 兼容协议的重排序（Rerank）调用服务。
 * <p>
 * 适用于 SiliconFlow、Jina、Cohere 兼容网关等提供 {@code POST /rerank} 的供应商，
 * 请求格式为 {@code {model, query, documents, top_n, return_documents}}，
 * 响应兼容 {@code {"results":[{"index":0,"relevance_score":0.9}]}} 以及直接返回数组
 * {@code [{"index":0,"score":0.9}]} 的网关实现。
 */
// 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：新增 OpenAI 兼容 Rerank 模型调用服务，支持 SiliconFlow BAAI/bge-reranker-v2-m3 等模型配置与检索重排序；代码来源：AI生成
@Slf4j
@Service
@RequiredArgsConstructor
public class RerankService {

    public record RerankResult(int index, double score) {}

    public static final String SAMPLE_QUERY = "苹果公司的主营业务是什么？";
    public static final List<String> SAMPLE_DOCUMENTS = List.of(
            "苹果公司（Apple Inc.）是一家美国科技公司，主要产品包括 iPhone、Mac 和 iPad。",
            "香蕉是一种常见的热带水果，富含钾元素和碳水化合物。"
    );

    private static final Pattern BASE_URL_VERSION_SUFFIX = Pattern.compile(".*/v\\d+$");

    private static final HttpClient SHARED_HTTP_CLIENT = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    private static final JdkClientHttpRequestFactory SHARED_REQUEST_FACTORY = buildRequestFactory();

    private final ModelProviderService modelProviderService;
    private final ObjectMapper objectMapper;

    /** Test seam — unit tests inject a RestClient backed by MockRestServiceServer. */
    private volatile RestClient restClientOverride;

    public void setRestClient(RestClient restClient) {
        this.restClientOverride = restClient;
    }

    private static JdkClientHttpRequestFactory buildRequestFactory() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(SHARED_HTTP_CLIENT);
        factory.setReadTimeout(Duration.ofSeconds(60));
        return factory;
    }

    /**
     * 对候选文本执行重排序，按相关性得分从高到低返回。
     *
     * @param modelConfig model_type='rerank' 的模型配置
     * @param query       查询文本
     * @param documents   候选文档文本
     * @param topN        返回条数（小于等于 0 时返回全部候选）
     */
    public List<RerankResult> rerank(ModelConfigEntity modelConfig, String query, List<String> documents, int topN) {
        if (modelConfig == null) {
            throw new MateClawException("err.llm.rerank_config_null", "Rerank 模型配置为空");
        }
        if (!StringUtils.hasText(query)) {
            throw new MateClawException("err.llm.rerank_query_required", "Rerank 查询内容不能为空");
        }
        if (documents == null || documents.isEmpty()) {
            return List.of();
        }

        ModelProviderEntity provider = modelProviderService.getProviderConfig(modelConfig.getProvider());
        if (provider == null) {
            throw new MateClawException("err.llm.rerank_provider_missing",
                    "Rerank 供应商不存在: " + modelConfig.getProvider());
        }
        ModelProtocol protocol = ModelProtocol.fromChatModel(provider.getChatModel());
        if (protocol != ModelProtocol.OPENAI_COMPATIBLE) {
            throw new MateClawException("err.llm.rerank_protocol_unsupported",
                    "Rerank 模型暂仅支持 OpenAI 兼容协议的供应商（如 SiliconFlow / Jina / 自定义 OpenAI 兼容服务），当前供应商协议为: "
                            + provider.getChatModel());
        }

        String apiKey = provider.getApiKey();
        boolean keyRequired = !Boolean.FALSE.equals(provider.getRequireApiKey());
        if (keyRequired && !modelProviderService.hasUsableApiKey(apiKey)) {
            throw new MateClawException("err.llm.rerank_key_missing",
                    "Provider API Key 未配置: " + provider.getProviderId());
        }

        Map<String, Object> kwargs = modelProviderService.readProviderGenerateKwargs(provider);
        String endpointUrl = resolveEndpointUrl(provider.getBaseUrl(), kwargs);
        int effectiveTopN = topN <= 0 ? documents.size() : Math.min(topN, documents.size());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", modelConfig.getModelName());
        body.put("query", query.trim());
        body.put("documents", documents);
        body.put("top_n", effectiveTopN);
        body.put("return_documents", false);

        RestClient client = restClientOverride != null
                ? restClientOverride
                : RestClient.builder().requestFactory(SHARED_REQUEST_FACTORY).build();

        RestClient.RequestBodySpec spec = client.post()
                .uri(endpointUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON);
        if (modelProviderService.hasUsableApiKey(apiKey)) {
            spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey.trim());
        }
        applyCustomHeaders(spec, kwargs);

        try {
            String responseBody = spec.body(body).retrieve().body(String.class);
            return parseRerankResponse(responseBody, documents.size(), effectiveTopN);
        } catch (RestClientResponseException e) {
            String detail = abbreviate(e.getResponseBodyAsString(), 300);
            log.warn("[Rerank] Request failed provider={} model={} status={} detail={}",
                    provider.getProviderId(), modelConfig.getModelName(), e.getStatusCode().value(), detail);
            throw new MateClawException("err.llm.rerank_failed",
                    "Rerank 请求失败 (HTTP " + e.getStatusCode().value() + "): " + detail);
        } catch (MateClawException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[Rerank] Call failed provider={} model={}: {}",
                    provider.getProviderId(), modelConfig.getModelName(), e.getMessage());
            throw new MateClawException("err.llm.rerank_failed",
                    "Rerank 调用异常: " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
        }
    }

    /** 测试重排序模型连通性：对两段内置文本排序并返回最高分结果。 */
    public List<RerankResult> testRerank(ModelConfigEntity modelConfig) {
        return rerank(modelConfig, SAMPLE_QUERY, SAMPLE_DOCUMENTS, 1);
    }

    List<RerankResult> parseRerankResponse(String body, int documentCount, int topN) {
        if (!StringUtils.hasText(body)) {
            throw new MateClawException("err.llm.rerank_bad_response", "Rerank 接口返回空响应");
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode results = root.isArray() ? root : root.path("results");
            if (!results.isArray()) {
                throw new MateClawException("err.llm.rerank_bad_response",
                        "Rerank 响应格式无法识别: " + abbreviate(body, 200));
            }
            List<RerankResult> parsed = new ArrayList<>();
            Set<Integer> seen = new HashSet<>();
            for (JsonNode node : results) {
                int index = node.path("index").asInt(-1);
                if (index < 0 || index >= documentCount || !seen.add(index)) continue;
                JsonNode scoreNode = node.get("relevance_score");
                if (scoreNode == null || !scoreNode.isNumber()) {
                    scoreNode = node.get("score");
                }
                double score = scoreNode != null && scoreNode.isNumber() ? scoreNode.asDouble() : 0.0;
                parsed.add(new RerankResult(index, score));
            }
            parsed.sort(Comparator.comparingDouble(RerankResult::score).reversed());
            return topN > 0 && parsed.size() > topN ? parsed.subList(0, topN) : parsed;
        } catch (MateClawException e) {
            throw e;
        } catch (Exception e) {
            throw new MateClawException("err.llm.rerank_bad_response",
                    "Rerank 响应解析失败: " + abbreviate(body, 200));
        }
    }

    /**
     * 解析完整的 Rerank 请求地址。
     * baseUrl 以 /v1 等版本段结尾（如 https://api.siliconflow.cn/v1）时拼接 /rerank，
     * 否则补全 /v1/rerank；也可通过 generateKwargs.rerankPath 显式指定路径。
     */
    static String resolveEndpointUrl(String baseUrl, Map<String, Object> kwargs) {
        if (!StringUtils.hasText(baseUrl)) {
            throw new MateClawException("err.llm.base_url_missing", "Base URL 未配置");
        }
        String clean = baseUrl.trim();
        while (clean.endsWith("/")) {
            clean = clean.substring(0, clean.length() - 1);
        }
        Object custom = ProviderGenerateKwargs.findOptionValue(kwargs, "rerankPath");
        if (custom instanceof String pathStr && StringUtils.hasText(pathStr)) {
            String path = pathStr.trim();
            if (path.startsWith("http://") || path.startsWith("https://")) {
                return path;
            }
            if (!path.startsWith("/")) {
                path = "/" + path;
            }
            if (BASE_URL_VERSION_SUFFIX.matcher(clean).matches() && path.startsWith("/v1/")) {
                path = path.substring(3);
            }
            return clean + path;
        }
        if (clean.endsWith("/rerank")) {
            return clean;
        }
        return BASE_URL_VERSION_SUFFIX.matcher(clean).matches()
                ? clean + "/rerank"
                : clean + "/v1/rerank";
    }

    @SuppressWarnings("unchecked")
    private void applyCustomHeaders(RestClient.RequestHeadersSpec<?> spec, Map<String, Object> kwargs) {
        if (kwargs == null) return;
        Object headers = ProviderGenerateKwargs.findOptionValue(kwargs, "customHeaders");
        if (!(headers instanceof Map)) {
            headers = kwargs.get("headers");
        }
        if (headers instanceof Map) {
            ((Map<String, Object>) headers).forEach((key, value) -> {
                if (key != null && value != null) {
                    spec.header(key, value.toString());
                }
            });
        }
    }

    private static String abbreviate(String text, int maxLen) {
        if (text == null || text.isBlank()) return "(empty body)";
        String clean = text.trim();
        return clean.length() > maxLen ? clean.substring(0, maxLen) + "..." : clean;
    }
}
