package vip.mate.wiki.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import vip.mate.llm.model.ModelConfigEntity;
import vip.mate.llm.rerank.RerankService;
import vip.mate.wiki.WikiProperties;
import vip.mate.wiki.dto.PageSearchResult;
import vip.mate.wiki.dto.WikiPageLite;
import vip.mate.wiki.dto.RelatedPageResult;
import vip.mate.wiki.metrics.WikiMetrics;
import vip.mate.wiki.model.WikiChunkEntity;
import vip.mate.wiki.model.WikiPageEntity;
import vip.mate.wiki.repository.WikiPageMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：验证 HybridRetriever 页面检索在配置 Rerank 后按相关性重排，失败或未配置时保持原排序；代码来源：AI生成
class HybridRetrieverRerankTest {

    private WikiPageService pageService;
    private WikiChunkService chunkService;
    private WikiEmbeddingService embeddingService;
    private WikiPageMapper pageMapper;
    private WikiContentNormalizer contentNormalizer;
    private WikiRerankService wikiRerankService;
    private HybridRetriever retriever;

    @BeforeEach
    void setUp() {
        pageService = mock(WikiPageService.class);
        chunkService = mock(WikiChunkService.class);
        embeddingService = mock(WikiEmbeddingService.class);
        WikiProperties properties = new WikiProperties();
        pageMapper = mock(WikiPageMapper.class);
        WikiMetrics metrics = mock(WikiMetrics.class);
        contentNormalizer = mock(WikiContentNormalizer.class);
        wikiRerankService = mock(WikiRerankService.class);

        retriever = new HybridRetriever(pageService, chunkService, embeddingService,
                properties, pageMapper, metrics, contentNormalizer);
        ReflectionTestUtils.setField(retriever, "wikiRerankService", wikiRerankService);

        when(pageMapper.searchFastIds(eq(1L), anyString(), anyInt())).thenReturn(List.of(10L, 20L));
        when(pageMapper.selectBatchLite(any())).thenReturn(List.of(
                new WikiPageLite(10L, "p10", "Page 10", "summary10"),
                new WikiPageLite(20L, "p20", "Page 20", "summary20")
        ));
        WikiPageEntity c10 = new WikiPageEntity();
        c10.setId(10L);
        c10.setContent("body 10");
        WikiPageEntity c20 = new WikiPageEntity();
        c20.setId(20L);
        c20.setContent("body 20");
        when(pageMapper.selectContentByIds(any())).thenReturn(List.of(c10, c20));
        when(contentNormalizer.extractImageRefs(anyString())).thenReturn(List.of());
    }

    @Test
    void search_reordersCandidatesByRerankScoreBeforeTopK() {
        ModelConfigEntity rerankModel = new ModelConfigEntity();
        rerankModel.setModelType("rerank");
        when(wikiRerankService.resolveModel(1L)).thenReturn(rerankModel);
        when(wikiRerankService.rerank(eq(1L), eq("q"), anyList(), eq(2)))
                .thenReturn(List.of(new RerankService.RerankResult(1, 0.95), new RerankService.RerankResult(0, 0.2)));

        List<PageSearchResult> results = retriever.search(1L, "q", "keyword", 2);

        assertEquals(2, results.size());
        assertEquals("p20", results.get(0).slug());
        assertEquals(0.95, results.get(0).score(), 1e-6);
        assertTrue(results.get(0).matchedBy().contains("rerank"));
        assertEquals("p10", results.get(1).slug());
    }

    @Test
    void search_keepsOriginalOrderWhenRerankCallFails() {
        ModelConfigEntity rerankModel = new ModelConfigEntity();
        rerankModel.setModelType("rerank");
        when(wikiRerankService.resolveModel(1L)).thenReturn(rerankModel);
        when(wikiRerankService.rerank(eq(1L), eq("q"), anyList(), eq(2)))
                .thenThrow(new RuntimeException("upstream 500"));

        List<PageSearchResult> results = retriever.search(1L, "q", "keyword", 2);

        assertEquals(2, results.size());
        assertEquals("p10", results.get(0).slug());
        assertEquals("p20", results.get(1).slug());
    }

    @Test
    void search_keepsOriginalOrderWhenNoRerankConfigured() {
        when(wikiRerankService.resolveModel(1L)).thenReturn(null);

        List<PageSearchResult> results = retriever.search(1L, "q", "keyword", 2);

        assertEquals(2, results.size());
        assertEquals("p10", results.get(0).slug());
        verify(wikiRerankService, never()).rerank(any(), anyString(), anyList(), anyInt());
    }

    // 修改人:祝奔；时间：2026-12-29T03:54:21.000Z；修改原因/内容：补充方案二闭环单测——阈值在 rerank 后 topK 前过滤、logits 归一化、未启用 rerank 时 RRF 分数归一化、relation_boost 进入重排池；代码来源：AI生成
    @Test
    void search_appliesScoreThresholdAfterRerankBeforeTopK() {
        ModelConfigEntity rerankModel = new ModelConfigEntity();
        rerankModel.setModelType("rerank");
        when(wikiRerankService.resolveModel(1L)).thenReturn(rerankModel);
        when(wikiRerankService.rerank(eq(1L), eq("q"), anyList(), eq(2)))
                .thenReturn(List.of(new RerankService.RerankResult(1, 0.95), new RerankService.RerankResult(0, 0.2)));

        List<PageSearchResult> results = retriever.search(1L, "q", "keyword", 2, 0.5);

        assertEquals(1, results.size());
        assertEquals("p20", results.get(0).slug());
        assertEquals(0.95, results.get(0).score(), 1e-6);
    }

    @Test
    void search_normalizesOutOfRangeRerankLogitsToUnitInterval() {
        ModelConfigEntity rerankModel = new ModelConfigEntity();
        rerankModel.setModelType("rerank");
        when(wikiRerankService.resolveModel(1L)).thenReturn(rerankModel);
        when(wikiRerankService.rerank(eq(1L), eq("q"), anyList(), eq(2)))
                .thenReturn(List.of(new RerankService.RerankResult(0, 2.0), new RerankService.RerankResult(1, -1.0)));

        List<PageSearchResult> results = retriever.search(1L, "q", "keyword", 2);

        assertEquals(2, results.size());
        assertEquals(1.0 / (1.0 + Math.exp(-2.0)), results.get(0).score(), 1e-6);
        assertTrue(results.get(0).score() > results.get(1).score());
    }

    @Test
    void search_normalizesRrfScoresWhenRerankNotAppliedInHybridMode() {
        when(embeddingService.isAvailable()).thenReturn(true);
        when(embeddingService.embedQuery(1L, "q")).thenReturn(new float[]{1f, 0f});

        WikiChunkEntity chunk = new WikiChunkEntity();
        chunk.setRawId(101L);
        chunk.setEmbedding(WikiEmbeddingService.floatsToBytes(new float[]{1f, 0f}));
        when(chunkService.listByKbId(1L)).thenReturn(List.of(chunk));

        WikiPageEntity page = new WikiPageEntity();
        page.setId(10L);
        page.setSourceRawIds("[101]");
        WikiPageEntity page20 = new WikiPageEntity();
        page20.setId(20L);
        page20.setSourceRawIds("[999]");
        when(pageService.listByKbId(1L)).thenReturn(List.of(page, page20));
        when(pageMapper.selectContentById(any())).thenReturn("body content");

        List<PageSearchResult> results = retriever.search(1L, "q", "hybrid", 2);

        assertEquals(2, results.size());
        assertEquals("p10", results.get(0).slug());
        assertEquals(1.0, results.get(0).score(), 1e-6);
        assertTrue(results.get(1).score() > 0 && results.get(1).score() <= 1.0);
    }

    @Test
    void search_relationBoostCandidatesEnterRerankPool() {
        WikiRelationService relationService = mock(WikiRelationService.class);
        ReflectionTestUtils.setField(retriever, "relationService", relationService);

        WikiPageEntity relEntity = new WikiPageEntity();
        relEntity.setId(30L);
        when(pageService.getBySlug(1L, "p30")).thenReturn(relEntity);
        when(relationService.relatedPages(eq(1L), eq("p10"), eq(3)))
                .thenReturn(List.of(new RelatedPageResult("p30", "Page 30", "summary30", 2.0, List.of("wikilink"))));

        Map<Long, WikiPageLite> lites = Map.of(
                10L, new WikiPageLite(10L, "p10", "Page 10", "summary10"),
                20L, new WikiPageLite(20L, "p20", "Page 20", "summary20"),
                30L, new WikiPageLite(30L, "p30", "Page 30", "summary30")
        );
        when(pageMapper.selectBatchLite(any())).thenAnswer(inv -> {
            List<Long> ids = new ArrayList<>(inv.getArgument(0));
            return ids.stream().filter(lites::containsKey).map(lites::get).toList();
        });
        when(pageMapper.selectContentByIds(any())).thenAnswer(inv -> {
            List<Long> ids = new ArrayList<>(inv.getArgument(0));
            List<WikiPageEntity> list = new ArrayList<>();
            for (Long id : ids) {
                WikiPageEntity e = new WikiPageEntity();
                e.setId(id);
                e.setContent("body " + id);
                list.add(e);
            }
            return list;
        });
        when(pageMapper.selectContentById(any())).thenReturn("body content");
        when(contentNormalizer.extractImageRefs(anyString())).thenReturn(List.of());

        ModelConfigEntity rerankModel = new ModelConfigEntity();
        rerankModel.setModelType("rerank");
        when(wikiRerankService.resolveModel(1L)).thenReturn(rerankModel);
        when(wikiRerankService.rerank(eq(1L), eq("q"), anyList(), anyInt())).thenAnswer(inv -> {
            List<String> docs = inv.getArgument(2);
            List<RerankService.RerankResult> out = new ArrayList<>();
            for (int i = 0; i < docs.size(); i++) {
                boolean isRelated = docs.get(i).contains("Page 30");
                out.add(new RerankService.RerankResult(i, isRelated ? 0.99 : 0.3));
            }
            out.sort((a, b) -> Double.compare(b.score(), a.score()));
            return out;
        });

        List<PageSearchResult> results = retriever.search(1L, "q", "keyword", 3);

        assertFalse(results.isEmpty());
        assertEquals("p30", results.get(0).slug());
        assertEquals(0.99, results.get(0).score(), 1e-6);
        assertTrue(results.get(0).matchedBy().contains("relation_boost"));
        assertTrue(results.get(0).matchedBy().contains("rerank"));
    }
}
