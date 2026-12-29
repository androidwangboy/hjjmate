package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：实现知识检索端口，委托本项目 HybridRetriever 检索并按相似度阈值过滤、校验知识库工作区归属；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-29T07:11:31.000Z；修改原因/内容：按知识库分段策略分流——非父子分段沿用 HybridRetriever.search，父子分段独立实现子块语义检索、按父块去重回溯父块全文（参照 dify format_retrieval_documents）；代码来源：AI生成

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import vip.mate.wiki.WikiProperties;
import vip.mate.wiki.dto.PageSearchResult;
import vip.mate.wiki.job.WikiChunkStrategy;
import vip.mate.wiki.model.WikiChildChunkEntity;
import vip.mate.wiki.model.WikiChunkEntity;
import vip.mate.wiki.model.WikiKnowledgeBaseEntity;
import vip.mate.wiki.repository.WikiChildChunkMapper;
import vip.mate.wiki.service.HybridRetriever;
import vip.mate.wiki.service.WikiChunkService;
import vip.mate.wiki.service.WikiEmbeddingService;
import vip.mate.wiki.service.WikiKnowledgeBaseService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 默认知识检索端口：复用 Wiki 的混合检索能力，不引入 Dify 向量库栈。
 */
@Component
public class DefaultDifyKnowledgeRetrievalPort implements DifyKnowledgeRetrievalPort {

    private static final int MAX_TOP_K = 50;

    private final HybridRetriever hybridRetriever;
    private final WikiKnowledgeBaseService kbService;
    private final WikiChildChunkMapper childChunkMapper;
    private final WikiChunkService chunkService;
    private final WikiEmbeddingService embeddingService;
    private final WikiProperties properties;
    private final ObjectMapper objectMapper;

    public DefaultDifyKnowledgeRetrievalPort(HybridRetriever hybridRetriever,
                                             WikiKnowledgeBaseService kbService,
                                             WikiChildChunkMapper childChunkMapper,
                                             WikiChunkService chunkService,
                                             WikiEmbeddingService embeddingService,
                                             WikiProperties properties,
                                             ObjectMapper objectMapper) {
        this.hybridRetriever = hybridRetriever;
        this.kbService = kbService;
        this.childChunkMapper = childChunkMapper;
        this.chunkService = chunkService;
        this.embeddingService = embeddingService;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public RetrievalResult retrieve(RetrievalRequest request) {
        if (request == null || request.datasetRefs() == null || request.datasetRefs().isEmpty()) {
            return new RetrievalResult(List.of());
        }
        Map<Long, WikiKnowledgeBaseEntity> visibleKbs = visibleKbs(request.workspaceId());
        int topK = Math.max(1, Math.min(request.topK(), MAX_TOP_K));
        double threshold = request.scoreThreshold() == null
                ? 0d : Math.max(0d, Math.min(1d, request.scoreThreshold()));
        String mode = request.mode() == null || request.mode().isBlank() ? "hybrid" : request.mode();

        List<Map<String, Object>> records = new ArrayList<>();
        for (String ref : request.datasetRefs()) {
            Long kbId = parseKbId(ref);
            if (kbId == null) continue;
            // 工作区隔离：只允许检索当前工作区可见的知识库。
            if (visibleKbs != null && !visibleKbs.containsKey(kbId)) continue;
            WikiKnowledgeBaseEntity kb = visibleKbs == null ? null : visibleKbs.get(kbId);
            String kbName = kb == null ? "" : kb.getName();
            // 修改人:祝奔；时间：2026-12-29T07:11:31.000Z；修改原因/内容：按知识库生效分段策略分流，父子分段走独立子块语义检索，其余沿用 HybridRetriever；代码来源：AI生成
            String strategy = WikiChunkStrategy.resolve(objectMapper, kb, properties.getChunkStrategy());
            if (WikiChunkStrategy.isParentChild(strategy)) {
                records.addAll(retrieveParentChild(kbId, kbName, request.query(), topK, threshold));
            } else {
                records.addAll(retrieveGeneric(kbId, kbName, request.query(), mode, topK, threshold));
            }
        }
        records.sort(Comparator.comparingDouble(
                (Map<String, Object> r) -> ((Number) r.getOrDefault("score", 0d)).doubleValue()).reversed());
        return records.size() > topK
                ? new RetrievalResult(new ArrayList<>(records.subList(0, topK)))
                : new RetrievalResult(records);
    }

    /** 非父子分段：委托 HybridRetriever.search，保持原有页级检索语义。 */
    private List<Map<String, Object>> retrieveGeneric(long kbId, String kbName, String query,
                                                       String mode, int topK, double threshold) {
        // 修改人:祝奔；时间：2026-12-29T03:54:21.000Z；修改原因/内容：将相似度阈值传入 HybridRetriever，在 Rerank 精排后、截断 topK 前过滤，避免低分候选先占满名额；代码来源：AI生成
        List<PageSearchResult> hits = hybridRetriever.search(kbId, query, mode, topK, threshold);
        if (hits == null) return List.of();
        List<Map<String, Object>> records = new ArrayList<>();
        for (PageSearchResult hit : hits) {
            if (hit == null || hit.score() < threshold) continue;
            Map<String, Object> record = new LinkedHashMap<>();
            record.put("kbId", kbId);
            record.put("kbName", kbName);
            record.put("slug", hit.slug());
            record.put("title", hit.title());
            record.put("summary", hit.summary());
            record.put("snippet", hit.snippet());
            record.put("score", hit.score());
            record.put("matchedBy", hit.matchedBy() == null ? List.of() : hit.matchedBy());
            record.put("reason", hit.reason());
            records.add(record);
        }
        return records;
    }

    /**
     * 父子分段专用检索（完全独立，不委托 HybridRetriever；参照 dify 的检索与
     * format_retrieval_documents 逻辑，仅做子块语义）：
     * <ol>
     *   <li>子块向量余弦打分并按 scoreThreshold 过滤；</li>
     *   <li>按 parentChunkId 分组去重，父块分数取命中子块最高分（max_score），并记录命中子块明细；</li>
     *   <li>按父块最高分降序取 topK，批量回溯父块全文作为喂给 LLM 的上下文；</li>
     *   <li>输出兼容 KnowledgeNode 的 record：snippet/content 为父块全文，childChunks 为命中子块明细。</li>
     * </ol>
     */
    // 修改人:祝奔；时间：2026-12-29T07:11:31.000Z；修改原因/内容：新增独立父子分段子块语义检索方法，参照 dify 子块召回、父块去重回溯与 max_score 口径；代码来源：AI生成
    private List<Map<String, Object>> retrieveParentChild(long kbId, String kbName, String query,
                                                          int topK, double threshold) {
        if (!embeddingService.isAvailable() || query == null || query.isBlank()) return List.of();
        float[] queryVec = embeddingService.embedQuery(kbId, query);
        if (queryVec == null) return List.of();

        List<WikiChildChunkEntity> allChildren = childChunkMapper.selectList(
                new LambdaQueryWrapper<WikiChildChunkEntity>()
                        .eq(WikiChildChunkEntity::getKbId, kbId));
        List<ScoredChild> scored = new ArrayList<>();
        for (WikiChildChunkEntity c : allChildren) {
            if (c == null || c.getEmbedding() == null || c.getParentChunkId() == null) continue;
            float score = WikiEmbeddingService.cosine(
                    queryVec, WikiEmbeddingService.bytesToFloats(c.getEmbedding()));
            if (score < threshold) continue;
            scored.add(new ScoredChild(c, score));
        }
        if (scored.isEmpty()) return List.of();
        scored.sort(Comparator.comparingDouble(ScoredChild::score).reversed());

        // 参照 dify format_retrieval_documents：按父块聚合去重，父块分数 = 命中子块 max_score。
        Map<Long, ParentGroup> byParent = new LinkedHashMap<>();
        for (ScoredChild sc : scored) {
            Long parentId = sc.child().getParentChunkId();
            ParentGroup group = byParent.computeIfAbsent(parentId, k -> new ParentGroup());
            group.maxScore = Math.max(group.maxScore, sc.score());
            Map<String, Object> childHit = new LinkedHashMap<>();
            childHit.put("id", sc.child().getId());
            childHit.put("ordinal", sc.child().getOrdinal());
            childHit.put("content", sc.child().getContent());
            childHit.put("score", sc.score());
            group.childHits.add(childHit);
        }

        List<Map.Entry<Long, ParentGroup>> ranked = byParent.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue().maxScore, a.getValue().maxScore))
                .limit(topK)
                .toList();
        if (ranked.isEmpty()) return List.of();

        List<Long> parentIds = ranked.stream().map(Map.Entry::getKey).toList();
        Map<Long, WikiChunkEntity> parentMap = new HashMap<>();
        for (WikiChunkEntity p : chunkService.listByIds(parentIds)) {
            parentMap.put(p.getId(), p);
        }

        List<Map<String, Object>> records = new ArrayList<>();
        for (Map.Entry<Long, ParentGroup> e : ranked) {
            WikiChunkEntity parent = parentMap.get(e.getKey());
            if (parent == null) continue;
            ParentGroup group = e.getValue();
            group.childHits.sort(Comparator.comparingDouble(
                    (Map<String, Object> c) -> ((Number) c.getOrDefault("score", 0d)).doubleValue()).reversed());
            // dify 将父块全文作为喂给 LLM 的 content；KnowledgeNode 从 snippet 拼 text，故此处 snippet 同为父块全文。
            String parentContent = parent.getContent() == null ? "" : parent.getContent();
            Map<String, Object> record = new LinkedHashMap<>();
            record.put("kbId", kbId);
            record.put("kbName", kbName);
            record.put("chunkId", parent.getId());
            record.put("slug", "");
            record.put("title", parent.getHeaderBreadcrumb() == null ? "" : parent.getHeaderBreadcrumb());
            record.put("summary", "");
            record.put("content", parentContent);
            record.put("snippet", parentContent);
            record.put("score", group.maxScore);
            record.put("matchedBy", List.of("semantic"));
            record.put("reason", "父子分段：子块语义命中，回溯父块上下文");
            record.put("childChunks", group.childHits);
            records.add(record);
        }
        return records;
    }

    private record ScoredChild(WikiChildChunkEntity child, float score) {}

    private static final class ParentGroup {
        double maxScore = Double.NEGATIVE_INFINITY;
        final List<Map<String, Object>> childHits = new ArrayList<>();
    }

    private Map<Long, WikiKnowledgeBaseEntity> visibleKbs(Long workspaceId) {
        // 运行期始终带工作区；为空时不做可见性过滤（仅供离线调试）。
        if (workspaceId == null) return null;
        Map<Long, WikiKnowledgeBaseEntity> kbs = new LinkedHashMap<>();
        kbService.listByWorkspace(workspaceId).forEach(kb -> kbs.put(kb.getId(), kb));
        return kbs;
    }

    private static Long parseKbId(String ref) {
        if (ref == null || ref.isBlank()) return null;
        try {
            long value = Long.parseLong(ref.trim());
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
