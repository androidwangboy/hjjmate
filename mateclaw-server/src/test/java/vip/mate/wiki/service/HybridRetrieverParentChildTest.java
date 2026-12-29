package vip.mate.wiki.service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import vip.mate.wiki.WikiProperties;
import vip.mate.wiki.metrics.WikiMetrics;
import vip.mate.wiki.model.WikiChildChunkEntity;
import vip.mate.wiki.model.WikiChunkEntity;
import vip.mate.wiki.model.WikiKnowledgeBaseEntity;
import vip.mate.wiki.repository.WikiChildChunkMapper;
import vip.mate.wiki.repository.WikiPageMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * HybridRetriever 父子分段检索测试：子块命中后回溯父块上下文并按 max_score 去重。
 */
// 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：新增父子分段检索回溯父块的单元测试；代码来源：AI生成
class HybridRetrieverParentChildTest {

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

    @Test
    void parentChildSearchGroupsByParentAndReturnsParentContext() {
        WikiPageService pageService = mock(WikiPageService.class);
        WikiChunkService chunkService = mock(WikiChunkService.class);
        WikiEmbeddingService embeddingService = mock(WikiEmbeddingService.class);
        WikiProperties properties = new WikiProperties();
        WikiPageMapper pageMapper = mock(WikiPageMapper.class);
        WikiMetrics metrics = mock(WikiMetrics.class);
        WikiContentNormalizer contentNormalizer = mock(WikiContentNormalizer.class);

        HybridRetriever retriever = new HybridRetriever(pageService, chunkService, embeddingService,
                properties, pageMapper, metrics, contentNormalizer);

        when(embeddingService.isAvailable()).thenReturn(true);
        when(embeddingService.embedQuery(eq(1L), anyString())).thenReturn(new float[]{1f, 0f});

        WikiKnowledgeBaseService kbService = mock(WikiKnowledgeBaseService.class);
        WikiKnowledgeBaseEntity kb = new WikiKnowledgeBaseEntity();
        kb.setConfigContent("{\"chunkStrategy\":\"parent_child\"}");
        when(kbService.getById(1L)).thenReturn(kb);
        ReflectionTestUtils.setField(retriever, "kbService", kbService);

        WikiChildChunkMapper childMapper = mock(WikiChildChunkMapper.class);
        // 两个子块同属父块 100，另一个子块属于父块 200
        when(childMapper.selectList(any())).thenReturn(List.of(
                child(1L, 100L, "child-a-low", new float[]{0.6f, 0.8f}),
                child(2L, 100L, "child-a-high", new float[]{0.99f, 0.1f}),
                child(3L, 200L, "child-b", new float[]{0.95f, 0.31f})
        ));
        ReflectionTestUtils.setField(retriever, "childChunkMapper", childMapper);

        when(chunkService.listByIds(anyCollection())).thenReturn(List.of(
                parent(100L, "PARENT-100-FULL-CONTEXT"), parent(200L, "PARENT-200-FULL-CONTEXT")));

        List<HybridRetriever.ChunkHit> hits = retriever.searchChunks(1L, "query", 5);

        assertThat(hits).hasSize(2);
        // 父块 100 因命中最高的子块分数排第一
        assertThat(hits.get(0).parentChunkId()).isEqualTo(100L);
        assertThat(hits.get(0).parentContent()).isEqualTo("PARENT-100-FULL-CONTEXT");
        assertThat(hits.get(0).contextText()).isEqualTo("PARENT-100-FULL-CONTEXT");
        assertThat(hits.get(0).snippet()).isEqualTo("child-a-high");
        assertThat(hits.get(0).chunkId()).isEqualTo(100L);
        assertThat(hits.get(1).parentContent()).isEqualTo("PARENT-200-FULL-CONTEXT");
    }
}
