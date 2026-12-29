package vip.mate.llm.rerank;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import vip.mate.exception.MateClawException;
import vip.mate.llm.model.ModelConfigEntity;
import vip.mate.llm.model.ModelProviderEntity;
import vip.mate.llm.service.ModelProviderService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：新增 RerankService 请求地址、报文解析、协议限制与错误处理单元测试；代码来源：AI生成
class RerankServiceTest {

    private ModelProviderService providerService;
    private RerankService rerankService;
    private MockRestServiceServer mockServer;
    private ModelProviderEntity provider;
    private Map<String, Object> kwargs;

    @BeforeEach
    void setUp() {
        providerService = mock(ModelProviderService.class);
        provider = new ModelProviderEntity();
        provider.setProviderId("siliconflow-cn");
        provider.setChatModel("OpenAIChatModel");
        provider.setBaseUrl("https://api.siliconflow.cn/v1");
        provider.setApiKey("sk-test-key");
        provider.setRequireApiKey(true);
        when(providerService.getProviderConfig("siliconflow-cn")).thenReturn(provider);
        when(providerService.hasUsableApiKey(anyString())).thenAnswer(inv -> {
            String s = inv.getArgument(0);
            return s != null && !s.isBlank();
        });
        kwargs = new HashMap<>();
        when(providerService.readProviderGenerateKwargs(any())).thenAnswer(inv -> kwargs);

        rerankService = new RerankService(providerService, new ObjectMapper());
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        rerankService.setRestClient(builder.build());
    }

    private ModelConfigEntity model() {
        ModelConfigEntity cfg = new ModelConfigEntity();
        cfg.setProvider("siliconflow-cn");
        cfg.setModelName("BAAI/bge-reranker-v2-m3");
        cfg.setModelType("rerank");
        return cfg;
    }

    @Test
    void rerank_postsSiliconFlowCompatiblePayloadAndParsesSortedResults() {
        mockServer.expect(requestTo("https://api.siliconflow.cn/v1/rerank"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer sk-test-key"))
                .andExpect(jsonPath("$.model").value("BAAI/bge-reranker-v2-m3"))
                .andExpect(jsonPath("$.query").value("query"))
                .andExpect(jsonPath("$.documents.length()").value(3))
                .andExpect(jsonPath("$.top_n").value(2))
                .andExpect(jsonPath("$.return_documents").value(false))
                .andRespond(withSuccess("{\"results\":["
                        + "{\"index\":1,\"relevance_score\":0.42},"
                        + "{\"index\":2,\"relevance_score\":0.97},"
                        + "{\"index\":0,\"relevance_score\":0.88}"
                        + "]}", MediaType.APPLICATION_JSON));

        List<RerankService.RerankResult> results = rerankService.rerank(
                model(), "query", List.of("d0", "d1", "d2"), 2);

        assertEquals(2, results.size());
        assertEquals(2, results.get(0).index());
        assertEquals(0.97, results.get(0).score(), 1e-6);
        assertEquals(0, results.get(1).index());
        mockServer.verify();
    }

    @Test
    void rerank_supportsArrayResponseAndCustomPath() {
        kwargs.put("rerankPath", "/custom/rerank");
        kwargs.put("customHeaders", Map.of("X-Custom", "yes"));
        provider.setBaseUrl("https://example.com/api/v1");

        // 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：修正 rerankPath 拼接预期为 baseUrl 之后（与 completionsPath 规则一致）；代码来源：AI生成
        mockServer.expect(requestTo("https://example.com/api/v1/custom/rerank"))
                .andExpect(header("X-Custom", "yes"))
                .andExpect(jsonPath("$.top_n").value(2))
                .andRespond(withSuccess("[{\"index\":1,\"score\":0.7},{\"index\":99,\"score\":0.9}]", MediaType.APPLICATION_JSON));

        List<RerankService.RerankResult> results = rerankService.rerank(
                model(), "q", List.of("a", "b"), 5);

        assertEquals(1, results.size());
        assertEquals(1, results.get(0).index());
        assertEquals(0.7, results.get(0).score(), 1e-6);
        mockServer.verify();
    }

    @Test
    void resolveEndpointUrl_handlesBaseUrlVariants() {
        assertEquals("https://api.siliconflow.cn/v1/rerank",
                RerankService.resolveEndpointUrl("https://api.siliconflow.cn/v1/", Map.of()));
        assertEquals("https://api.jina.ai/v1/rerank",
                RerankService.resolveEndpointUrl("https://api.jina.ai", Map.of()));
        assertEquals("https://example.com/v3/rerank",
                RerankService.resolveEndpointUrl("https://example.com/v3", Map.of()));
        assertEquals("https://example.com/base/full/rerank",
                RerankService.resolveEndpointUrl("https://example.com/base", Map.of("rerankPath", "full/rerank")));
    }

    @Test
    void rerank_rejectsNonOpenAiCompatibleProvider() {
        provider.setChatModel("DashScopeChatModel");
        MateClawException ex = assertThrows(MateClawException.class,
                () -> rerankService.rerank(model(), "q", List.of("doc"), 1));
        assertEquals("err.llm.rerank_protocol_unsupported", ex.getMsgKey());
    }

    @Test
    void rerank_wrapsUpstreamHttpError() {
        mockServer.expect(requestTo("https://api.siliconflow.cn/v1/rerank"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("{\"error\":\"model not found\"}"));

        MateClawException ex = assertThrows(MateClawException.class,
                () -> rerankService.rerank(model(), "q", List.of("doc"), 1));
        assertEquals("err.llm.rerank_failed", ex.getMsgKey());
        assertTrue(ex.getMessage().contains("model not found"));
        mockServer.verify();
    }
}
