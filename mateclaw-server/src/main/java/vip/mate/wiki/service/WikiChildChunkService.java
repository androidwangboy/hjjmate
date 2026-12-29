package vip.mate.wiki.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vip.mate.wiki.dto.WikiChunkDraft;
import vip.mate.wiki.model.WikiChildChunkEntity;
import vip.mate.wiki.repository.WikiChildChunkMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * Wiki 子块服务（父子分段，参照 dify 两表法）
 * <p>
 * 父块沿用 {@link WikiChunkService}（mate_wiki_chunk），子块落在本服务对应的
 * {@code mate_wiki_child_chunk}。子块按父块分组做 hash 级增量对账：内容未变的
 * 子块保留（含 embedding），变化的重建，避免每次重处理都浪费 embedding 调用。
 *
 * @author MateClaw Team
 */
// 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：新增父子分段子块服务，提供按父块分组的 hash 增量对账与级联清理；代码来源：AI生成
@Slf4j
@Service
@RequiredArgsConstructor
public class WikiChildChunkService {

    private final WikiChildChunkMapper childChunkMapper;

    /**
     * 按父块分组持久化子块。
     * <p>
     * 对每个父块内的子块做 hash 增量对账（以 ordinal 对齐）：内容 hash 相同的
     * 保留原行（保护 embedding），否则重建；父块下多余的子块删除。
     *
     * @param kbId      知识库 ID
     * @param rawId     原始材料 ID
     * @param byParent  parentChunkId → 该父块下有序的子块草稿列表
     * @return 持久化后的子块 ID 列表
     */
    @Transactional
    public List<Long> persistChildChunks(Long kbId, Long rawId, Map<Long, List<WikiChunkDraft>> byParent) {
        if (byParent == null || byParent.isEmpty()) return List.of();
        List<WikiChildChunkEntity> existing = listByRawId(rawId);
        Map<Long, List<WikiChildChunkEntity>> oldByParent = new HashMap<>();
        for (WikiChildChunkEntity e : existing) {
            oldByParent.computeIfAbsent(e.getParentChunkId(), k -> new ArrayList<>()).add(e);
        }

        List<Long> resultIds = new ArrayList<>();
        Set<Long> keptIds = new HashSet<>();
        int retained = 0, rebuilt = 0;

        for (Map.Entry<Long, List<WikiChunkDraft>> entry : byParent.entrySet()) {
            Long parentId = entry.getKey();
            List<WikiChunkDraft> drafts = entry.getValue();
            if (drafts == null || drafts.isEmpty()) continue;

            Map<Integer, WikiChildChunkEntity> oldByOrdinal = new HashMap<>();
            for (WikiChildChunkEntity e : oldByParent.getOrDefault(parentId, List.of())) {
                oldByOrdinal.put(e.getOrdinal(), e);
            }

            for (int i = 0; i < drafts.size(); i++) {
                WikiChunkDraft draft = drafts.get(i);
                String hash = computeHash(draft.content());
                WikiChildChunkEntity old = oldByOrdinal.get(i);
                if (old != null && hash.equals(old.getContentHash())) {
                    // hash 相同 → 保留原行（含 embedding），仅刷新偏移与结构元数据
                    boolean changed = false;
                    if (!Objects.equals(old.getStartOffset(), draft.startOffset())) {
                        old.setStartOffset(draft.startOffset()); changed = true;
                    }
                    if (!Objects.equals(old.getEndOffset(), draft.endOffset())) {
                        old.setEndOffset(draft.endOffset()); changed = true;
                    }
                    if (!Objects.equals(old.getPageNumber(), draft.pageNumber())) {
                        old.setPageNumber(draft.pageNumber()); changed = true;
                    }
                    if (!Objects.equals(old.getTokenCount(), draft.tokenCount())) {
                        old.setTokenCount(draft.tokenCount()); changed = true;
                    }
                    if (!Objects.equals(old.getHeaderBreadcrumb(), draft.headerBreadcrumb())) {
                        old.setHeaderBreadcrumb(draft.headerBreadcrumb()); changed = true;
                    }
                    if (!Objects.equals(old.getSourceSection(), draft.sourceSection())) {
                        old.setSourceSection(draft.sourceSection()); changed = true;
                    }
                    if (changed) {
                        childChunkMapper.updateById(old);
                    }
                    resultIds.add(old.getId());
                    keptIds.add(old.getId());
                    retained++;
                } else {
                    WikiChildChunkEntity entity = buildEntity(kbId, rawId, parentId, i, draft, hash);
                    childChunkMapper.insert(entity);
                    resultIds.add(entity.getId());
                    keptIds.add(entity.getId());
                    rebuilt++;
                }
            }
        }

        int deleted = 0;
        for (WikiChildChunkEntity old : existing) {
            if (!keptIds.contains(old.getId())) {
                childChunkMapper.deleteById(old.getId());
                deleted++;
            }
        }
        log.info("[WikiChildChunk] Persisted for raw={}: retained={}, rebuilt={}, deleted={}",
                rawId, retained, rebuilt, deleted);
        return resultIds;
    }

    public List<WikiChildChunkEntity> listByRawId(Long rawId) {
        return childChunkMapper.selectList(
                new LambdaQueryWrapper<WikiChildChunkEntity>()
                        .eq(WikiChildChunkEntity::getRawId, rawId)
                        .orderByAsc(WikiChildChunkEntity::getParentChunkId)
                        .orderByAsc(WikiChildChunkEntity::getOrdinal));
    }

    public List<WikiChildChunkEntity> listByKbId(Long kbId) {
        return childChunkMapper.selectList(
                new LambdaQueryWrapper<WikiChildChunkEntity>()
                        .eq(WikiChildChunkEntity::getKbId, kbId)
                        .orderByAsc(WikiChildChunkEntity::getRawId)
                        .orderByAsc(WikiChildChunkEntity::getParentChunkId)
                        .orderByAsc(WikiChildChunkEntity::getOrdinal));
    }

    public List<WikiChildChunkEntity> listByParentChunkId(Long parentChunkId) {
        return childChunkMapper.selectList(
                new LambdaQueryWrapper<WikiChildChunkEntity>()
                        .eq(WikiChildChunkEntity::getParentChunkId, parentChunkId)
                        .orderByAsc(WikiChildChunkEntity::getOrdinal));
    }

    @Transactional
    public void deleteByRawId(Long rawId) {
        int deleted = childChunkMapper.delete(
                new LambdaQueryWrapper<WikiChildChunkEntity>()
                        .eq(WikiChildChunkEntity::getRawId, rawId));
        if (deleted > 0) {
            log.info("[WikiChildChunk] Deleted {} child chunks for raw={}", deleted, rawId);
        }
    }

    @Transactional
    public void deleteByKbId(Long kbId) {
        int deleted = childChunkMapper.delete(
                new LambdaQueryWrapper<WikiChildChunkEntity>()
                        .eq(WikiChildChunkEntity::getKbId, kbId));
        if (deleted > 0) {
            log.info("[WikiChildChunk] Deleted {} child chunks for kbId={}", deleted, kbId);
        }
    }

    private WikiChildChunkEntity buildEntity(Long kbId, Long rawId, Long parentChunkId, int ordinal,
                                              WikiChunkDraft draft, String hash) {
        WikiChildChunkEntity entity = new WikiChildChunkEntity();
        entity.setKbId(kbId);
        entity.setRawId(rawId);
        entity.setParentChunkId(parentChunkId);
        entity.setOrdinal(ordinal);
        entity.setContent(draft.content());
        entity.setCharCount(draft.content().length());
        entity.setStartOffset(draft.startOffset());
        entity.setEndOffset(draft.endOffset());
        entity.setContentHash(hash);
        entity.setPageNumber(draft.pageNumber());
        entity.setTokenCount(draft.tokenCount());
        entity.setHeaderBreadcrumb(draft.headerBreadcrumb());
        entity.setSourceSection(draft.sourceSection());
        return entity;
    }

    private String computeHash(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            log.warn("[WikiChildChunk] Hash computation failed: {}", e.getMessage());
            return "HASH_ERROR_" + content.length();
        }
    }
}
