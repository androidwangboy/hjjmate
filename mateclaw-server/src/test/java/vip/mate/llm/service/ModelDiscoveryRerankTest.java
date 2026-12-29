package vip.mate.llm.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import vip.mate.llm.model.ModelConfigEntity;
import vip.mate.llm.model.ModelProviderEntity;
import vip.mate.llm.model.TestResult;
import vip.mate.llm.oauth.OpenAIOAuthService;
import vip.mate.llm.rerank.RerankService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：新增 rerank 模型 ID 识别、发现探针/单模型测试路由与批量添加 modelType 写入测试；代码来源：AI生成
class ModelDiscoveryRerankTest {

    @Test
    void isRerankModelId_detectsCommonRerankers() {
        assertTrue(ModelDiscoveryService.isRerankModelId("BAAI/bge-reranker-v2-m3"));
        assertTrue(ModelDiscoveryService.isRerankModelId("jina-reranker-v2-base-multilingual"));
        assertTrue(ModelDiscoveryService.isRerankModelId("rerank-v3.5"));
        assertTrue(ModelDiscoveryService.isRerankModelId("BGE-Reranker-Large"));
        assertFalse(ModelDiscoveryService.isRerankModelId("BAAI/bge-m3"));
        assertFalse(ModelDiscoveryService.isRerankModelId("qwen-plus"));
        assertFalse(ModelDiscoveryService.isRerankModelId(null));
    }

    @Test
    void testModel_routesRerankToRerankProbeInsteadOfChatCompletions() {
        ModelProviderService providerService = mock(ModelProviderService.class);
        ModelConfigService configService = mock(ModelConfigService.class);
        RerankService rerankService = mock(RerankService.class);
        ModelProviderEntity provider = new ModelProviderEntity();
        provider.setProviderId("siliconflow-cn");
        provider.setChatModel("OpenAIChatModel");
        when(providerService.getProviderConfig("siliconflow-cn")).thenReturn(provider);
        when(rerankService.testRerank(any(ModelConfigEntity.class)))
                .thenReturn(List.of(new RerankService.RerankResult(1, 0.8765)));

        ModelDiscoveryService service = new ModelDiscoveryService(
                providerService, configService, new ObjectMapper(), mock(OpenAIOAuthService.class));
        service.setRerankService(rerankService);

        TestResult result = service.testModel("siliconflow-cn", "BAAI/bge-reranker-v2-m3");

        assertTrue(result.isSuccess(), () -> "expected success but got error: " + result.getErrorMessage());
        assertTrue(result.getMessage().contains("0.8765"));
        verify(rerankService).testRerank(any(ModelConfigEntity.class));
    }

    @Test
    void batchAddModels_persistsRerankModelTypeForRerankIds() {
        ModelProviderService providerService = mock(ModelProviderService.class);
        ModelConfigService configService = mock(ModelConfigService.class);
        ModelProviderEntity provider = new ModelProviderEntity();
        provider.setProviderId("siliconflow-cn");
        provider.setChatModel("OpenAIChatModel");
        when(providerService.getProviderConfig("siliconflow-cn")).thenReturn(provider);
        when(configService.listModelsByProvider("siliconflow-cn")).thenReturn(List.of());

        ModelDiscoveryService service = new ModelDiscoveryService(
                providerService, configService, new ObjectMapper(), mock(OpenAIOAuthService.class));

        int added = service.batchAddModels("siliconflow-cn",
                List.of("BAAI/bge-reranker-v2-m3", "Qwen/Qwen2.5-7B-Instruct"));

        assertEquals(2, added);
        verify(configService).addModelToProvider("siliconflow-cn", "BAAI/bge-reranker-v2-m3",
                "BAAI/bge-reranker-v2-m3", false, "rerank");
        verify(configService).addModelToProvider("siliconflow-cn", "Qwen/Qwen2.5-7B-Instruct",
                "Qwen/Qwen2.5-7B-Instruct", false, "chat");
    }
}
