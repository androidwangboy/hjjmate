package vip.mate.wiki.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import vip.mate.wiki.WikiProperties;
import vip.mate.wiki.dto.ImageRef;
import vip.mate.wiki.dto.PageSearchResult;
import vip.mate.wiki.dto.RelatedPageResult;
import vip.mate.wiki.dto.WikiPageLite;
import vip.mate.wiki.job.WikiChunkStrategy;
import vip.mate.wiki.metrics.WikiMetrics;
import vip.mate.wiki.model.WikiChildChunkEntity;
import vip.mate.wiki.model.WikiChunkEntity;
import vip.mate.wiki.repository.WikiChildChunkMapper;
import vip.mate.wiki.model.WikiPageEntity;
import vip.mate.wiki.repository.WikiPageMapper;
import vip.mate.wiki.retrieval.SnippetExtractor;
import vip.mate.llm.rerank.RerankService;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * RFC-011 + RFC-032: Hybrid retrieval service.
 * <p>
 * Three search modes: keyword (DB LIKE), semantic (chunk vectors),
 * hybrid (RRF fusion). RFC-032 adds: N+1 fix, two-phase keyword search,
 * relation boost, snippet extraction, and PageSearchResult DTO.
 */
@Slf4j
@Service
public class HybridRetriever {

    private final WikiPageService pageService;
    private final WikiChunkService chunkService;
    private final WikiEmbeddingService embeddingService;
    private final WikiProperties properties;
    private final WikiPageMapper pageMapper;
    private final WikiMetrics metrics;
    private final WikiContentNormalizer contentNormalizer;

    @Autowired(required = false)
    private WikiRelationService relationService;

    // 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：字段注入子块 Mapper 与 ObjectMapper，避免改动构造器签名；代码来源：AI生成
    @Autowired(required = false)
    private WikiChildChunkMapper childChunkMapper;

    @Autowired(required = false)
    private ObjectMapper objectMapper;

    // 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：字段注入知识库重排序服务，避免改变构造器签名影响既有单测；代码来源：AI生成
    @Autowired(required = false)
    private WikiRerankService wikiRerankService;

    private static final int RERANK_MAX_CANDIDATES = 50;
    private static final int RERANK_MAX_DOC_CHARS = 4000;

    // 修改人:祝奔；时间：2026-12-29T03:54:21.000Z；修改原因/内容：关系扩展候选改为按头部分数相对比例赋值并参与统一排序，替代旧固定 0.15 常量避免尺度失衡；代码来源：AI生成
    private static final double RELATION_BOOST_RELATIVE = 0.5;

    /** Cap how many image references one search hit carries — large pages can have
     *  dozens; we only need a couple of thumbnails for the result panel. */
    private static final int MAX_IMAGE_REFS_PER_HIT = 3;

    public HybridRetriever(WikiPageService pageService,
                            WikiChunkService chunkService,
                            WikiEmbeddingService embeddingService,
                            WikiProperties properties,
                            WikiPageMapper pageMapper,
                            WikiMetrics metrics,
                            WikiContentNormalizer contentNormalizer) {
        this.pageService = pageService;
        this.chunkService = chunkService;
        this.embeddingService = embeddingService;
        this.properties = properties;
        this.pageMapper = pageMapper;
        this.metrics = metrics;
        this.contentNormalizer = contentNormalizer;
    }

    public enum Mode { KEYWORD, SEMANTIC, HYBRID }

    /**
     * Legacy page hit record (kept for backward compatibility).
     */
    public record PageHit(Long pageId, String slug, String title, String summary, double score) {}

    /**
     * Chunk-level search result (semantic search).
     * <p>
     * RFC-051 PR-1c: {@code pageNumber} and {@code headerBreadcrumb} are
     * populated when the chunk has those columns set (lazy ingest with
     * preprocessor on, or backfilled chunks). Both are nullable.
     */
    public record ChunkHit(Long chunkId, Long rawId, String snippet, float score,
                            Integer pageNumber, String headerBreadcrumb,
                            Long parentChunkId, String parentContent) {

        /** Backwards-compatible factory for callers that don't yet pass metadata. */
        public ChunkHit(Long chunkId, Long rawId, String snippet, float score) {
            this(chunkId, rawId, snippet, score, null, null, null, null);
        }

        /** Backwards-compatible factory for callers that don't pass parent context. */
        public ChunkHit(Long chunkId, Long rawId, String snippet, float score,
                        Integer pageNumber, String headerBreadcrumb) {
            this(chunkId, rawId, snippet, score, pageNumber, headerBreadcrumb, null, null);
        }

        /**
         * 检索命中后用于喂给 LLM 的上下文：父子分段模式下为父块全文，
         * 通用模式下回退为子块/snippet 文本。
         */
        public String contextText() {
            return parentContent != null && !parentContent.isBlank() ? parentContent : snippet;
        }
    }

    /**
     * RFC-032: Enhanced search returning PageSearchResult with snippet and matchedBy metadata.
     */
    public List<PageSearchResult> search(Long kbId, String query, String modeStr, int topK) {
        return search(kbId, query, modeStr, topK, null);
    }

    // 修改人:祝奔；时间：2026-12-29T03:54:21.000Z；修改原因/内容：方案二闭环——支持 scoreThreshold 在 Rerank 精排后、截断 topK 前过滤；未启用或回退时归一化 RRF 分数并保证 relation_boost 候选公平参与竞争；代码来源：AI生成
    public List<PageSearchResult> search(Long kbId, String query, String modeStr, int topK, Double scoreThreshold) {
        Mode mode = parseMode(modeStr);

        long startNanos = System.nanoTime();
        if (topK <= 0) {
            metrics.recordRetrieval(mode.name().toLowerCase(),
                    Duration.ofNanos(System.nanoTime() - startNanos), 0);
            return List.of();
        }

        int recallLimit = rerankCandidateLimit(topK);
        List<RankedItem> semantic = List.of();
        List<RankedItem> keyword = List.of();

        if (mode != Mode.KEYWORD && embeddingService.isAvailable()) {
            semantic = semanticSearch(kbId, query, recallLimit);
        }
        if (mode != Mode.SEMANTIC) {
            keyword = keywordSearch(kbId, query, recallLimit);
        }

        if (mode == Mode.SEMANTIC && semantic.isEmpty()) {
            keyword = keywordSearch(kbId, query, recallLimit);
        }

        List<RankedItem> fused;
        if (mode == Mode.KEYWORD || semantic.isEmpty()) {
            fused = keyword;
        } else if (mode == Mode.SEMANTIC) {
            fused = semantic;
        } else {
            fused = rrfFuse(semantic, keyword, 60);
        }

        // RFC-032: Relation boost (1-hop expansion on top-3 seeds)
        fused = applyRelationBoost(fused, kbId, topK);

        Map<Long, String> contentCache = new HashMap<>();
        PageRerankOutcome rerankOutcome = applyPageRerank(kbId, query, fused, topK, contentCache);
        List<RankedItem> ordered = rerankOutcome.applied()
                ? rerankOutcome.items()
                : normalizeFallbackScores(rerankOutcome.items());
        ordered = ordered.stream()
                .sorted(Comparator.comparingDouble(RankedItem::score).reversed())
                .toList();

        double threshold = scoreThreshold == null ? 0d : Math.max(0d, Math.min(1d, scoreThreshold));
        List<RankedItem> filtered = threshold > 0
                ? ordered.stream().filter(ri -> ri.score() >= threshold).toList()
                : ordered;

        // Batch-fetch page info (N+1 fix)；预留余量以便跳过系统页后仍能补足 topK
        int liteFetchLimit = Math.min(filtered.size(), Math.max(topK * 4, 30));
        List<Long> candidateIds = filtered.stream().limit(liteFetchLimit).map(ri -> ri.pageId).toList();
        if (candidateIds.isEmpty()) {
            metrics.recordRetrieval(mode.name().toLowerCase(),
                    Duration.ofNanos(System.nanoTime() - startNanos), 0);
            return List.of();
        }

        Map<Long, WikiPageLite> liteMap = pageMapper.selectBatchLite(candidateIds)
            .stream().collect(Collectors.toMap(WikiPageLite::id, p -> p));

        // Build result with snippets
        List<PageSearchResult> results = new ArrayList<>();
        for (RankedItem ri : filtered) {
            if (results.size() >= topK) break;
            WikiPageLite lite = liteMap.get(ri.pageId);
            if (lite == null) continue;
            // RFC-051 PR-2: hide system pages (overview / log) from search results.
            if (lite.isSystem()) continue;

            String snippet = null;
            List<ImageRef> imageRefs = List.of();
            String content = contentCache.containsKey(ri.pageId)
                    ? contentCache.get(ri.pageId)
                    : pageMapper.selectContentById(ri.pageId);
            if (content != null) {
                snippet = SnippetExtractor.extract(content, query);
                // Surface up to N image references inline with the hit so the UI
                // can render thumbnails without re-fetching the page body.
                List<ImageRef> all = contentNormalizer.extractImageRefs(content);
                imageRefs = all.size() > MAX_IMAGE_REFS_PER_HIT
                        ? all.subList(0, MAX_IMAGE_REFS_PER_HIT)
                        : all;
            }

            String reason = buildReason(lite, ri.matchedBy, query);
            // RFC-051 §9.4: when the entry came from relation boost, override / append
            // the reason with the seed slug + dominant signals so callers can explain
            // why an out-of-search-corpus page surfaced.
            if (ri.relationReason() != null && !ri.relationReason().isBlank()) {
                reason = (reason == null || reason.isBlank())
                        ? ri.relationReason()
                        : reason + " · " + ri.relationReason();
            }
            results.add(new PageSearchResult(
                lite.slug(), lite.title(), lite.summary(),
                snippet != null ? snippet : lite.summary(),
                ri.matchedBy, reason, ri.score, imageRefs));
        }
        metrics.recordRetrieval(mode.name().toLowerCase(),
                Duration.ofNanos(System.nanoTime() - startNanos), results.size());
        return results;
    }

    /**
     * Legacy searchPages — returns PageHit for backward compatibility.
     */
    public List<PageHit> searchPages(Long kbId, String query, String modeStr, int topK) {
        return search(kbId, query, modeStr, topK).stream()
            .map(r -> new PageHit(null, r.slug(), r.title(), r.summary(), r.score()))
            .toList();
    }

    /**
     * Chunk-level semantic search.
     */
    // 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：分块语义检索在返回 topK 前支持 Rerank 模型重排（通用与父子分段均支持）；代码来源：AI生成
    public List<ChunkHit> searchChunks(Long kbId, String query, int topK) {
        if (!embeddingService.isAvailable()) return List.of();

        float[] queryVec = embeddingService.embedQuery(kbId, query);
        if (queryVec == null) return List.of();

        if (isParentChildKb(kbId) && childChunkMapper != null) {
            return searchChildChunksThenParent(kbId, query, queryVec, topK);
        }

        List<WikiChunkEntity> allChunks = chunkService.listByKbId(kbId);

        List<ChunkHit> candidates = allChunks.stream()
                .filter(c -> c.getEmbedding() != null)
                .map(c -> {
                    float[] chunkVec = WikiEmbeddingService.bytesToFloats(c.getEmbedding());
                    float score = WikiEmbeddingService.cosine(queryVec, chunkVec);
                    String snippet = c.getContent().length() > 300
                            ? c.getContent().substring(0, 300) + "..."
                            : c.getContent();
                    return new ChunkHit(c.getId(), c.getRawId(), snippet, score,
                            c.getPageNumber(), c.getHeaderBreadcrumb());
                })
                .sorted(Comparator.comparingDouble(ChunkHit::score).reversed())
                .limit(rerankCandidateLimit(topK))
                .toList();

        if (wikiRerankService == null || candidates.isEmpty()) {
            return candidates.stream().limit(topK).toList();
        }
        Map<Long, String> fullContentById = new HashMap<>();
        for (WikiChunkEntity c : allChunks) {
            fullContentById.putIfAbsent(c.getId(), c.getContent());
        }
        // 修改人:祝奔；时间：2026-12-29T06:04:54.000Z；修改原因/内容：方案一——通用分块级 rerank 文档复用 buildRerankDocument 的 query 居中窗口，避免长 chunk 硬截前 4000 字丢失命中位置；代码来源：AI生成
        List<String> docs = candidates.stream()
                .map(h -> buildRerankDocument(h.headerBreadcrumb(), null,
                        fullContentById.getOrDefault(h.chunkId(), h.contextText()), query))
                .toList();
        return applyChunkRerank(kbId, query, candidates, docs, topK);
    }

    /**
     * 判断 KB 是否启用父子分段策略。
     * 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：父子分段开关解析（供检索层判断）；代码来源：AI生成
     */
    private boolean isParentChildKb(Long kbId) {
        if (kbService == null) return false;
        try {
            vip.mate.wiki.model.WikiKnowledgeBaseEntity kb = kbService.getById(kbId);
            String strategy = WikiChunkStrategy.resolve(objectMapper, kb, properties.getChunkStrategy());
            return WikiChunkStrategy.isParentChild(strategy);
        } catch (RuntimeException e) {
            log.debug("[HybridRetriever] chunk strategy resolve failed for kbId={}: {}", kbId, e.getMessage());
            return false;
        }
    }

    @Autowired(required = false)
    private vip.mate.wiki.service.WikiKnowledgeBaseService kbService;

    /**
     * 父子分段检索（参照 dify format_retrieval_documents）：子块向量余弦 → 按父块分组去重 →
     * 父块分数取命中子块最高分（max_score）→ 批量取父块全文作为上下文，snippet 保留最佳子块片段。
     */
    private List<ChunkHit> searchChildChunksThenParent(Long kbId, String query, float[] queryVec, int topK) {
        List<WikiChildChunkEntity> allChildren = childChunkMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<WikiChildChunkEntity>()
                        .eq(WikiChildChunkEntity::getKbId, kbId));

        List<ScoredChild> scored = new ArrayList<>();
        for (WikiChildChunkEntity c : allChildren) {
            if (c.getEmbedding() == null || c.getParentChunkId() == null) continue;
            float s = WikiEmbeddingService.cosine(queryVec, WikiEmbeddingService.bytesToFloats(c.getEmbedding()));
            scored.add(new ScoredChild(c, s));
        }
        scored.sort((a, b) -> Float.compare(b.score, a.score));
        if (scored.isEmpty()) return List.of();

        Map<Long, ChildGroup> byParent = new LinkedHashMap<>();
        for (ScoredChild sc : scored) {
            ChildGroup g = byParent.computeIfAbsent(sc.child.getParentChunkId(), k -> new ChildGroup());
            g.maxScore = Math.max(g.maxScore, sc.score);
            if (g.bestChild == null || sc.score > g.bestScore) {
                g.bestChild = sc.child;
                g.bestScore = sc.score;
            }
        }

        List<Map.Entry<Long, ChildGroup>> ranked = byParent.entrySet().stream()
                .sorted((a, b) -> Float.compare(b.getValue().maxScore, a.getValue().maxScore))
                .limit(rerankCandidateLimit(topK))
                .toList();
        if (ranked.isEmpty()) return List.of();

        List<Long> parentIds = ranked.stream().map(Map.Entry::getKey).toList();
        Map<Long, WikiChunkEntity> parentMap = new HashMap<>();
        for (WikiChunkEntity p : chunkService.listByIds(parentIds)) {
            parentMap.put(p.getId(), p);
        }

        List<ChunkHit> results = new ArrayList<>();
        List<String> docs = new ArrayList<>();
        for (Map.Entry<Long, ChildGroup> e : ranked) {
            Long parentId = e.getKey();
            WikiChunkEntity parent = parentMap.get(parentId);
            if (parent == null) continue;
            WikiChildChunkEntity bestChild = e.getValue().bestChild;
            String childText = bestChild.getContent() == null ? "" : bestChild.getContent();
            String snippet = childText.length() > 300 ? childText.substring(0, 300) + "..." : childText;
            Integer pageNumber = bestChild.getPageNumber() != null
                    ? bestChild.getPageNumber() : parent.getPageNumber();
            String breadcrumb = bestChild.getHeaderBreadcrumb() != null && !bestChild.getHeaderBreadcrumb().isBlank()
                    ? bestChild.getHeaderBreadcrumb() : parent.getHeaderBreadcrumb();
            // chunkId 取父块 ID，保证按 chunkId 回查父块表的消费方（citation/compile）可用
            results.add(new ChunkHit(parent.getId(), parent.getRawId(), snippet, e.getValue().maxScore,
                    pageNumber, breadcrumb, parentId, parent.getContent()));
            // 修改人:祝奔；时间：2026-12-29T06:04:54.000Z；修改原因/内容：方案一——父子分段 rerank 文档复用 buildRerankDocument 的 query 居中窗口，bestChild 文本置前并叠加围绕 query 命中的父块片段，避免长父块硬截前 4000 字丢失命中；代码来源：AI生成
            String childTextForRerank = bestChild.getContent() != null ? bestChild.getContent() : "";
            String parentTextForRerank = parent.getContent() != null ? parent.getContent() : "";
            docs.add(buildRerankDocument(breadcrumb, childTextForRerank, parentTextForRerank, query));
        }
        return applyChunkRerank(kbId, query, results, docs, topK);
    }

    private record ScoredChild(WikiChildChunkEntity child, float score) {}

    private static final class ChildGroup {
        WikiChildChunkEntity bestChild;
        float bestScore = Float.NEGATIVE_INFINITY;
        float maxScore = Float.NEGATIVE_INFINITY;
    }

    // ==================== Internal methods ====================

    /** Semantic search: chunk cosine → aggregate to page level, then merged
     *  with direct page-level cosine when a page has its own embedding.
     *  The page-level signal covers synthesis pages whose vocabulary doesn't
     *  appear in any source raw's chunks. */
    private List<RankedItem> semanticSearch(Long kbId, String query, int limit) {
        float[] queryVec = embeddingService.embedQuery(kbId, query);
        if (queryVec == null) return List.of();

        List<WikiChunkEntity> allChunks = chunkService.listByKbId(kbId);

        Map<Long, Float> chunkScores = new HashMap<>();
        for (WikiChunkEntity chunk : allChunks) {
            if (chunk.getEmbedding() == null || chunk.getRawId() == null) continue;
            float[] vec = WikiEmbeddingService.bytesToFloats(chunk.getEmbedding());
            float score = WikiEmbeddingService.cosine(queryVec, vec);
            chunkScores.merge(chunk.getRawId(), score, Math::max);
        }
        // 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：parent_child 模式下父块不嵌向量，语义分数改由子块余弦按 rawId 聚合；代码来源：AI生成
        if (isParentChildKb(kbId) && childChunkMapper != null) {
            List<WikiChildChunkEntity> allChildren = childChunkMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<WikiChildChunkEntity>()
                            .eq(WikiChildChunkEntity::getKbId, kbId));
            for (WikiChildChunkEntity c : allChildren) {
                if (c.getEmbedding() == null || c.getRawId() == null) continue;
                float score = WikiEmbeddingService.cosine(queryVec, WikiEmbeddingService.bytesToFloats(c.getEmbedding()));
                chunkScores.merge(c.getRawId(), score, Math::max);
            }
        }

        List<WikiPageEntity> allPages = pageService.listByKbId(kbId);
        Map<Long, Double> pageScores = new HashMap<>();
        for (WikiPageEntity page : allPages) {
            // Direct page-level signal: the page carries its own embedding
            // (typical for transformation synthesis pages).
            if (page.getEmbedding() != null) {
                float[] pageVec = WikiEmbeddingService.bytesToFloats(page.getEmbedding());
                float pageScore = WikiEmbeddingService.cosine(queryVec, pageVec);
                pageScores.merge(page.getId(), (double) pageScore, Math::max);
            }
            // Transitive signal: chunks of any source raw this page references.
            String rawIds = page.getSourceRawIds();
            if (rawIds == null) continue;
            for (String rawIdStr : rawIds.replaceAll("[\\[\\]\\s]", "").split(",")) {
                try {
                    long rawId = Long.parseLong(rawIdStr.trim());
                    Float score = chunkScores.get(rawId);
                    if (score != null) {
                        pageScores.merge(page.getId(), (double) score, Math::max);
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

        return pageScores.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .limit(limit)
                .map(e -> new RankedItem(e.getKey(), e.getValue(), List.of("semantic")))
                .toList();
    }

    /**
     * RFC-032: Two-phase keyword search — fast path (title+summary) first,
     * full content search only if needed to fill topK.
     */
    private List<RankedItem> keywordSearch(Long kbId, String query, int limit) {
        String kw = "%" + query.toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_") + "%";

        // Phase 1: fast path (title + summary only)
        List<Long> fastIds = pageMapper.searchFastIds(kbId, kw, limit);

        List<RankedItem> ranked = new ArrayList<>();
        for (int i = 0; i < fastIds.size(); i++) {
            ranked.add(new RankedItem(fastIds.get(i), 1.0 / (i + 1), List.of("title")));
        }

        if (fastIds.size() >= limit) return ranked;

        // Phase 2: full content search (supplement)
        List<Long> contentIds = pageMapper.searchContentIds(kbId, kw, fastIds, limit - fastIds.size());
        for (int i = 0; i < contentIds.size(); i++) {
            ranked.add(new RankedItem(contentIds.get(i),
                    1.0 / (fastIds.size() + i + 1), List.of("content")));
        }

        return ranked;
    }

    /** RRF fusion: score = Σ 1/(k + rank_i) */
    private List<RankedItem> rrfFuse(List<RankedItem> a, List<RankedItem> b, int k) {
        Map<Long, Double> fused = new HashMap<>();
        Map<Long, List<String>> matchedByMap = new HashMap<>();

        for (int i = 0; i < a.size(); i++) {
            fused.merge(a.get(i).pageId, 1.0 / (k + i + 1), Double::sum);
            matchedByMap.computeIfAbsent(a.get(i).pageId, x -> new ArrayList<>()).addAll(a.get(i).matchedBy);
        }
        for (int i = 0; i < b.size(); i++) {
            fused.merge(b.get(i).pageId, 1.0 / (k + i + 1), Double::sum);
            matchedByMap.computeIfAbsent(b.get(i).pageId, x -> new ArrayList<>()).addAll(b.get(i).matchedBy);
        }

        return fused.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .map(e -> new RankedItem(e.getKey(), e.getValue(),
                        matchedByMap.getOrDefault(e.getKey(), List.of()).stream().distinct().toList()))
                .toList();
    }

    /**
     * RFC-032: 1-hop relation boost on top-3 seed pages.
     * <p>
     * RFC-051 §9.4 makes the boost magnitude data-driven instead of a flat
     * constant when {@code mate.wiki.use-normalized-relation-boost} is on.
     */
    private List<RankedItem> applyRelationBoost(List<RankedItem> hits, Long kbId, int topK) {
        if (relationService == null || hits.isEmpty()) return hits;

        List<Long> seedIds = hits.stream().limit(3).map(h -> h.pageId).toList();
        // Per-candidate aggregate raw score (sum of contributions from each seed-relation
        // pair) plus a remembered "best" reason — the seed that contributed the highest
        // relation score and its dominant signals. Used for the human-readable reason
        // surfaced via PageSearchResult.reason.
        Map<Long, Double> rawScoreMap = new HashMap<>();
        Map<Long, RelationReasonRecord> reasonMap = new HashMap<>();

        for (Long seedId : seedIds) {
            List<WikiPageLite> seedLites = pageMapper.selectBatchLite(List.of(seedId));
            if (seedLites.isEmpty()) continue;
            WikiPageLite seed = seedLites.get(0);
            // RFC-051 PR-5: don't expand 1-hop neighborhood from a system page seed.
            // Otherwise the overview / log neighborhood — typically every page that
            // shares a raw with them — leaks into search results via boost. PR-2's
            // result-emit filter drops the system pages themselves; this guard ensures
            // we don't even use them as expansion roots.
            if (seed.isSystem()) continue;
            try {
                relationService.relatedPages(kbId, seed.slug(), 3)
                    .forEach(r -> {
                        WikiPageEntity relPage = pageService.getBySlug(kbId, r.slug());
                        if (relPage == null) return;
                        rawScoreMap.merge(relPage.getId(), r.score(), Double::sum);
                        // Keep the strongest single seed→neighbor pair as the reason.
                        RelationReasonRecord existing = reasonMap.get(relPage.getId());
                        if (existing == null || r.score() > existing.contribution) {
                            reasonMap.put(relPage.getId(),
                                new RelationReasonRecord(seed.slug(), r.signals(), r.score()));
                        }
                    });
            } catch (Exception e) {
                log.debug("[HybridRetriever] Relation boost failed for seed {}: {}", seed.slug(), e.getMessage());
            }
        }

        Set<Long> existingIds = hits.stream().map(h -> h.pageId).collect(Collectors.toSet());
        rawScoreMap.keySet().removeAll(existingIds);

        if (rawScoreMap.isEmpty()) return hits;

        // 修改人:祝奔；时间：2026-12-29T03:54:21.000Z；修改原因/内容：关联扩展候选分数按当前最高分相对缩放并重新排序混入候选池，使其能进入 Rerank 精排池参与竞争；代码来源：AI生成
        double maxHitScore = hits.stream().mapToDouble(h -> h.score()).max().orElse(0.0);
        double maxRaw = rawScoreMap.values().stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
        Map<Long, Double> boostMap = new HashMap<>();
        if (maxHitScore > 0 && maxRaw > 0) {
            final double maxRawF = maxRaw;
            rawScoreMap.forEach((pid, raw) ->
                    boostMap.put(pid, maxHitScore * RELATION_BOOST_RELATIVE * (raw / maxRawF)));
        } else {
            rawScoreMap.keySet().forEach(pid -> boostMap.put(pid, 0.0));
        }

        List<RankedItem> expanded = new ArrayList<>(hits);
        boostMap.forEach((pid, score) -> {
            RelationReasonRecord rr = reasonMap.get(pid);
            String reason = rr == null ? null : formatRelationReason(rr);
            expanded.add(new RankedItem(pid, score, List.of("relation_boost"), reason));
        });
        expanded.sort(Comparator.comparingDouble(RankedItem::score).reversed());
        return expanded;
    }

    // 修改人:祝奔；时间：2026-12-29T03:54:21.000Z；修改原因/内容：完善页面级与分块级 Rerank 辅助——返回是否真正应用重排、归一化模型分数到 [0,1]、长正文围绕 query 取片段、未打分尾巴统一置 0 防止混入 RRF 低分；代码来源：AI生成
    private record PageRerankOutcome(List<RankedItem> items, boolean applied) {}

    private int rerankCandidateLimit(int topK) {
        return Math.min(RERANK_MAX_CANDIDATES, Math.max(topK * 3, 20));
    }

    private static String truncateForRerank(String text) {
        if (text == null) return "";
        return text.length() > RERANK_MAX_DOC_CHARS ? text.substring(0, RERANK_MAX_DOC_CHARS) : text;
    }

    /** 部分供应商返回 logits（可能为负或 >1），统一归一化到 [0,1] 供阈值过滤与百分比展示使用。 */
    private static double normalizeRerankScore(double score) {
        if (Double.isNaN(score) || Double.isInfinite(score)) return 0.0;
        if (score >= 0.0 && score <= 1.0) return score;
        return 1.0 / (1.0 + Math.exp(-score));
    }

    /** 构造重排文档：标题 + 摘要 + 围绕 query 命中的正文片段，避免长文只截前 4000 字漏掉命中位置。 */
    private static String buildRerankDocument(String title, String summary, String content, String query) {
        StringBuilder sb = new StringBuilder();
        if (title != null) sb.append(title);
        if (summary != null && !summary.isBlank()) sb.append('\n').append(summary);

        String excerpt = "";
        if (content != null && !content.isBlank()) {
            String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            int idx = q.isEmpty() ? -1 : content.toLowerCase(Locale.ROOT).indexOf(q);
            if (idx < 0 && q.contains(" ")) {
                for (String token : q.split("\\s+")) {
                    if (token.length() < 2) continue;
                    idx = content.toLowerCase(Locale.ROOT).indexOf(token);
                    if (idx >= 0) break;
                }
            }
            if (idx >= 0) {
                int start = Math.max(0, idx - 600);
                int end = Math.min(content.length(), idx + q.length() + 1200);
                excerpt = content.substring(start, end);
            } else {
                excerpt = content;
            }
        }
        sb.append('\n').append(excerpt);
        return truncateForRerank(sb.toString());
    }

    /** Rerank 未启用或调用失败回退时，RRF 原始分（~0.016-0.033）按最高分归一化到 (0,1]，避免前端显示 2% 或被阈值误杀。 */
    private static List<RankedItem> normalizeFallbackScores(List<RankedItem> items) {
        if (items.isEmpty()) return items;
        double maxScore = items.stream().mapToDouble(RankedItem::score).max().orElse(0.0);
        if (maxScore <= 0 || maxScore >= 0.2) return items;
        final double scale = maxScore;
        return items.stream()
                .map(ri -> new RankedItem(ri.pageId, Math.min(1.0, ri.score() / scale), ri.matchedBy, ri.relationReason()))
                .toList();
    }

    private PageRerankOutcome applyPageRerank(Long kbId, String query, List<RankedItem> fused, int topK,
                                              Map<Long, String> contentCache) {
        if (wikiRerankService == null || fused.isEmpty() || query == null || query.isBlank()) {
            return new PageRerankOutcome(fused, false);
        }
        try {
            if (wikiRerankService.resolveModel(kbId) == null) return new PageRerankOutcome(fused, false);

            int poolSize = Math.min(fused.size(), Math.max(topK, rerankCandidateLimit(topK)));
            List<RankedItem> pool = fused.stream().limit(poolSize).toList();
            List<Long> poolIds = pool.stream().map(ri -> ri.pageId).toList();
            List<WikiPageLite> lites = pageMapper.selectBatchLite(poolIds);
            if (lites == null || lites.isEmpty()) return new PageRerankOutcome(fused, false);
            Map<Long, WikiPageLite> liteMap = lites.stream()
                    .collect(Collectors.toMap(WikiPageLite::id, p -> p, (a, b) -> a));

            List<WikiPageEntity> contents = pageMapper.selectContentByIds(poolIds);
            Map<Long, String> fetchedContent = new HashMap<>();
            if (contents != null) {
                for (WikiPageEntity p : contents) {
                    fetchedContent.put(p.getId(), p.getContent());
                    contentCache.put(p.getId(), p.getContent());
                }
            }

            List<RankedItem> eligible = new ArrayList<>();
            List<String> docs = new ArrayList<>();
            for (RankedItem ri : pool) {
                WikiPageLite lite = liteMap.get(ri.pageId);
                if (lite == null || lite.isSystem()) continue;
                String body = fetchedContent.get(ri.pageId);
                if (body == null) body = lite.summary() != null ? lite.summary() : "";
                eligible.add(ri);
                docs.add(buildRerankDocument(lite.title(), lite.summary(), body, query));
            }
            if (eligible.isEmpty()) return new PageRerankOutcome(fused, false);

            List<RerankService.RerankResult> ranked =
                    wikiRerankService.rerank(kbId, query, docs, eligible.size());
            if (ranked == null || ranked.isEmpty()) return new PageRerankOutcome(fused, false);

            List<RankedItem> reordered = new ArrayList<>();
            boolean[] used = new boolean[eligible.size()];
            for (RerankService.RerankResult r : ranked) {
                if (r.index() < 0 || r.index() >= eligible.size() || used[r.index()]) continue;
                used[r.index()] = true;
                RankedItem item = eligible.get(r.index());
                List<String> matchedBy = new ArrayList<>(item.matchedBy);
                if (!matchedBy.contains("rerank")) matchedBy.add("rerank");
                reordered.add(new RankedItem(item.pageId, normalizeRerankScore(r.score()), matchedBy, item.relationReason()));
            }
            // 模型未返回的候选与池外候选统一置 0 分排在末尾，避免原始 RRF 分（或 1.0）混入 [0,1] 重排分序列
            for (int i = 0; i < eligible.size(); i++) {
                if (!used[i]) {
                    RankedItem item = eligible.get(i);
                    reordered.add(new RankedItem(item.pageId, 0.0, item.matchedBy, item.relationReason()));
                }
            }
            if (fused.size() > poolSize) {
                for (RankedItem tail : fused.subList(poolSize, fused.size())) {
                    reordered.add(new RankedItem(tail.pageId, 0.0, tail.matchedBy, tail.relationReason()));
                }
            }
            return new PageRerankOutcome(reordered, true);
        } catch (Exception e) {
            log.warn("[HybridRetriever] Page rerank failed for kbId={}, fallback to original order: {}",
                    kbId, e.getMessage());
            return new PageRerankOutcome(fused, false);
        }
    }

    private List<ChunkHit> applyChunkRerank(Long kbId, String query, List<ChunkHit> candidates,
                                            List<String> documents, int topK) {
        if (wikiRerankService == null || candidates.isEmpty() || query == null || query.isBlank()
                || documents.size() != candidates.size()) {
            return candidates.stream().limit(topK).toList();
        }
        try {
            if (wikiRerankService.resolveModel(kbId) == null) {
                return candidates.stream().limit(topK).toList();
            }
            List<String> docs = documents.stream().map(HybridRetriever::truncateForRerank).toList();
            List<RerankService.RerankResult> ranked =
                    wikiRerankService.rerank(kbId, query, docs, candidates.size());
            if (ranked == null || ranked.isEmpty()) {
                return candidates.stream().limit(topK).toList();
            }
            List<ChunkHit> reordered = new ArrayList<>();
            boolean[] used = new boolean[candidates.size()];
            for (RerankService.RerankResult r : ranked) {
                if (r.index() < 0 || r.index() >= candidates.size() || used[r.index()]) continue;
                used[r.index()] = true;
                ChunkHit c = candidates.get(r.index());
                reordered.add(new ChunkHit(c.chunkId(), c.rawId(), c.snippet(), (float) normalizeRerankScore(r.score()),
                        c.pageNumber(), c.headerBreadcrumb(), c.parentChunkId(), c.parentContent()));
            }
            for (int i = 0; i < candidates.size(); i++) {
                if (!used[i]) {
                    ChunkHit c = candidates.get(i);
                    reordered.add(new ChunkHit(c.chunkId(), c.rawId(), c.snippet(), 0.0f,
                            c.pageNumber(), c.headerBreadcrumb(), c.parentChunkId(), c.parentContent()));
                }
            }
            return reordered.stream().limit(topK).toList();
        } catch (Exception e) {
            log.warn("[HybridRetriever] Chunk rerank failed for kbId={}, fallback to original order: {}",
                    kbId, e.getMessage());
            return candidates.stream().limit(topK).toList();
        }
    }

    private String buildReason(WikiPageLite lite, List<String> matchedBy, String query) {
        if (matchedBy.contains("rerank")) return "Reranked by relevance model";
        if (matchedBy.contains("relation_boost")) return "Structurally related to top search results";
        if (matchedBy.contains("title") && matchedBy.contains("semantic")) return "Title and semantic match";
        if (matchedBy.contains("title")) return "Title match";
        if (matchedBy.contains("semantic")) return "Semantic similarity";
        if (matchedBy.contains("content")) return "Content match";
        return "Keyword match";
    }

    private Mode parseMode(String mode) {
        if (mode == null || mode.isBlank()) {
            String defaultMode = properties.getSearchDefaultMode();
            return switch (defaultMode) {
                case "keyword" -> Mode.KEYWORD;
                case "semantic" -> Mode.SEMANTIC;
                default -> Mode.HYBRID;
            };
        }
        return switch (mode.toLowerCase()) {
            case "keyword" -> Mode.KEYWORD;
            case "semantic" -> Mode.SEMANTIC;
            default -> Mode.HYBRID;
        };
    }

    /**
     * RFC-051 §9.4: optional human-readable explanation for relation boost
     * entries. {@code null} when this RankedItem wasn't produced by the
     * relation pass.
     */
    private record RankedItem(Long pageId, double score, List<String> matchedBy, String relationReason) {
        /** Back-compat ctor — keyword/semantic items don't carry a relation reason. */
        RankedItem(Long pageId, double score, List<String> matchedBy) {
            this(pageId, score, matchedBy, null);
        }
    }

    /** Internal: which seed/signals contributed the strongest relation pull to a candidate. */
    private record RelationReasonRecord(String seedSlug, List<String> signals, double contribution) {}

    private static String formatRelationReason(RelationReasonRecord r) {
        if (r == null) return null;
        StringBuilder sb = new StringBuilder("related to '").append(r.seedSlug()).append("'");
        if (r.signals() != null && !r.signals().isEmpty()) {
            sb.append(" via ").append(String.join("+", r.signals()));
        }
        return sb.toString();
    }
}
