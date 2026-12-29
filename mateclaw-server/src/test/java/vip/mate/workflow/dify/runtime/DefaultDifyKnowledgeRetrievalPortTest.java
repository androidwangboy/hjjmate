package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-29T07:14:50.000Z；修改原因/内容：新增知识检索端口分流与父子分段子块语义检索单元测试；代码来源：AI生成

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import vip.mate.wiki.WikiProperties;
import vip.mate.wiki.dto.PageSearchResult;
import vip.mate.wiki.model.WikiChildChunkEntity;
import vip.mate.wiki.model.WikiChunkEntity;
import vip.mate.wiki.model.WikiKnowledgeBaseEntity;
import vip.mate.wiki.repository.WikiChildChunkMapper;
import vip.mate.wiki.service.HybridRetriever;
import vip.mate.wiki.service.WikiChunkService;
import vip.mate.wiki.service.WikiEmbeddingService;
import vip.mate.wiki.service.WikiKnowledgeBaseService;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DefaultDifyKnowledgeRetrievalPortTest {

    private static WikiChildChunkEntity child(long id, long parentId, String content, float[] vec) {
        WikiChildChunkEntity c = new WikiChildChunkEntity();
        c.setId(id);
        c.setKbId(1L);
        c.setRawId(10L);
        c.setParentChunkId(parentId);
        c.setOrdinal((int) id);
        c.setContent(content);
        c.setEmbedding(WikiEmbeddingService.floatsToBytes(vec));
        return c;
    }

    private static WikiChunkEntity parent(long id, String content) {
        WikiChunkEntity p = new WikiChunkEntity();
        p.setId(id);
        p.setKbId(1L);
        p.setRawId(10L);
        p.setContent(content);
        return p;
    }

    private DefaultDifyKnowledgeRetrievalPort port(HybridRetriever hybridRetriever,
                                                   WikiKnowledgeBaseService kbService,
                                                   WikiChildChunkMapper childChunkMapper,
                                                   WikiChunkService chunkService,
                                                   WikiEmbeddingService embeddingService,
                                                   WikiProperties properties) {
        return new DefaultDifyKnowledgeRetrievalPort(hybridRetriever, kbService, childChunkMapper,
                chunkService, embeddingService, properties, new ObjectMapper());
    }

    private static WikiKnowledgeBaseService kbServiceWithStrategy(String strategy) {
        WikiKnowledgeBaseService kbService = mock(WikiKnowledgeBaseService.class);
        WikiKnowledgeBaseEntity kb = new WikiKnowledgeBaseEntity();
        kb.setId(1L);
        kb.setName("KB-1");
        kb.setConfigContent("{\"chunkStrategy\":\"" + strategy + "\"}");
        when(kbService.listByWorkspace(42L)).thenReturn(List.of(kb));
        return kbService;
    }

    @Test
    void parentChildKbUsesIndependentChildSemanticSearchAndReturnsParentContext() {
        HybridRetriever hybridRetriever = mock(HybridRetriever.class);
        WikiKnowledgeBaseService kbService = kbServiceWithStrategy("parent_child");
        WikiChildChunkMapper childChunkMapper = mock(WikiChildChunkMapper.class);
        WikiChunkService chunkService = mock(WikiChunkService.class);
        WikiEmbeddingService embeddingService = mock(WikiEmbeddingService.class);
        WikiProperties properties = new WikiProperties();

        when(embeddingService.isAvailable()).thenReturn(true);
        when(embeddingService.embedQuery(eq(1L), eq("query"))).thenReturn(new float[]{1f, 0f});
        when(childChunkMapper.selectList(any())).thenReturn(List.of(
                child(1L, 100L, "child-a-low", new float[]{0.6f, 0.8f}),
                child(2L, 100L, "child-a-high", new float[]{0.99f, 0.1f}),
                child(3L, 200L, "child-b", new float[]{0.95f, 0.31f})));
        when(chunkService.listByIds(anyCollection())).thenReturn(List.of(
                parent(100L, "PARENT-100"), parent(200L, "PARENT-200")));

        var port = port(hybridRetriever, kbService, childChunkMapper, chunkService, embeddingService, properties);
        var result = port.retrieve(new DifyKnowledgeRetrievalPort.RetrievalRequest(
                "query", List.of("1"), "hybrid", 5, 0.9d, 42L));

        verifyNoInteractions(hybridRetriever);
        assertThat(result.records()).hasSize(2);
        Map<String, Object> first = result.records().get(0);
        assertThat(first.get("chunkId")).isEqualTo(100L);
        assertThat(first.get("content")).isEqualTo("PARENT-100");
        assertThat(first.get("snippet")).isEqualTo("PARENT-100");
        assertThat((Double) first.get("score")).isGreaterThan((Double) result.records().get(1).get("score"));
        // 低分子块被阈值过滤，父块 100 只保留命中子块 child-a-high
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> childChunks = (List<Map<String, Object>>) first.get("childChunks");
        assertThat(childChunks).hasSize(1);
        assertThat(childChunks.get(0).get("content")).isEqualTo("child-a-high");
    }

    @Test
    void genericKbDelegatesToHybridRetriever() {
        HybridRetriever hybridRetriever = mock(HybridRetriever.class);
        WikiKnowledgeBaseService kbService = kbServiceWithStrategy("generic");
        WikiChildChunkMapper childChunkMapper = mock(WikiChildChunkMapper.class);
        WikiChunkService chunkService = mock(WikiChunkService.class);
        WikiEmbeddingService embeddingService = mock(WikiEmbeddingService.class);
        WikiProperties properties = new WikiProperties();

        when(hybridRetriever.search(eq(1L), eq("query"), eq("hybrid"), eq(5), eq(0.0d)))
                .thenReturn(List.of(PageSearchResult.of("slug-1", "Title", "Summary", "Snippet",
                        List.of("semantic"), "reason", 0.8d)));

        var port = port(hybridRetriever, kbService, childChunkMapper, chunkService, embeddingService, properties);
        var result = port.retrieve(new DifyKnowledgeRetrievalPort.RetrievalRequest(
                "query", List.of("1"), "hybrid", 5, 0.0d, 42L));

        verify(hybridRetriever).search(eq(1L), eq("query"), eq("hybrid"), eq(5), eq(0.0d));
        verifyNoInteractions(childChunkMapper, chunkService, embeddingService);
        assertThat(result.records()).hasSize(1);
        assertThat(result.records().get(0).get("slug")).isEqualTo("slug-1");
        assertThat(result.records().get(0).get("snippet")).isEqualTo("Snippet");
    }
}
