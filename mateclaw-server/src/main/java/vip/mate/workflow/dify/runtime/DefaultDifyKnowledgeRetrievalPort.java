package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：实现知识检索端口，委托本项目 HybridRetriever 检索并按相似度阈值过滤、校验知识库工作区归属；代码来源：AI生成

import org.springframework.stereotype.Component;
import vip.mate.wiki.dto.PageSearchResult;
import vip.mate.wiki.service.HybridRetriever;
import vip.mate.wiki.service.WikiKnowledgeBaseService;

import java.util.ArrayList;
import java.util.Comparator;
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

    public DefaultDifyKnowledgeRetrievalPort(HybridRetriever hybridRetriever, WikiKnowledgeBaseService kbService) {
        this.hybridRetriever = hybridRetriever;
        this.kbService = kbService;
    }

    @Override
    public RetrievalResult retrieve(RetrievalRequest request) {
        if (request == null || request.datasetRefs() == null || request.datasetRefs().isEmpty()) {
            return new RetrievalResult(List.of());
        }
        Map<Long, String> kbNames = visibleKbNames(request.workspaceId());
        int topK = Math.max(1, Math.min(request.topK(), MAX_TOP_K));
        double threshold = request.scoreThreshold() == null
                ? 0d : Math.max(0d, Math.min(1d, request.scoreThreshold()));
        String mode = request.mode() == null || request.mode().isBlank() ? "hybrid" : request.mode();

        List<Map<String, Object>> records = new ArrayList<>();
        for (String ref : request.datasetRefs()) {
            Long kbId = parseKbId(ref);
            if (kbId == null) continue;
            // 工作区隔离：只允许检索当前工作区可见的知识库。
            if (kbNames != null && !kbNames.containsKey(kbId)) continue;
            // 修改人:祝奔；时间：2026-12-29T03:54:21.000Z；修改原因/内容：将相似度阈值传入 HybridRetriever，在 Rerank 精排后、截断 topK 前过滤，避免低分候选先占满名额；代码来源：AI生成
            List<PageSearchResult> hits = hybridRetriever.search(kbId, request.query(), mode, topK, threshold);
            if (hits == null) continue;
            for (PageSearchResult hit : hits) {
                if (hit == null || hit.score() < threshold) continue;
                Map<String, Object> record = new LinkedHashMap<>();
                record.put("kbId", kbId);
                record.put("kbName", kbNames == null ? "" : kbNames.get(kbId));
                record.put("slug", hit.slug());
                record.put("title", hit.title());
                record.put("summary", hit.summary());
                record.put("snippet", hit.snippet());
                record.put("score", hit.score());
                record.put("matchedBy", hit.matchedBy() == null ? List.of() : hit.matchedBy());
                record.put("reason", hit.reason());
                records.add(record);
            }
        }
        records.sort(Comparator.comparingDouble(
                (Map<String, Object> r) -> ((Number) r.getOrDefault("score", 0d)).doubleValue()).reversed());
        return records.size() > topK
                ? new RetrievalResult(new ArrayList<>(records.subList(0, topK)))
                : new RetrievalResult(records);
    }

    private Map<Long, String> visibleKbNames(Long workspaceId) {
        // 运行期始终带工作区；为空时不做可见性过滤（仅供离线调试）。
        if (workspaceId == null) return null;
        Map<Long, String> names = new LinkedHashMap<>();
        kbService.listByWorkspace(workspaceId).forEach(kb -> names.put(kb.getId(), kb.getName()));
        return names;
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
