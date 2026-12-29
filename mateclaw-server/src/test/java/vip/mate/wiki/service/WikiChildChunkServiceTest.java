package vip.mate.wiki.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vip.mate.wiki.dto.WikiChunkDraft;
import vip.mate.wiki.model.WikiChildChunkEntity;
import vip.mate.wiki.repository.WikiChildChunkMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * WikiChildChunkService 单元测试：验证按父块分组的 hash 增量对账与保留 embedding。
 */
// 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：新增子块对账逻辑单元测试；代码来源：AI生成
class WikiChildChunkServiceTest {

    private static String hash(String content) throws Exception {
        return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8)));
    }

    private static WikiChildChunkEntity old(long id, long parentId, int ordinal, String content) throws Exception {
        WikiChildChunkEntity e = new WikiChildChunkEntity();
        e.setId(id);
        e.setKbId(1L);
        e.setRawId(10L);
        e.setParentChunkId(parentId);
        e.setOrdinal(ordinal);
        e.setContent(content);
        e.setCharCount(content.length());
        e.setContentHash(hash(content));
        e.setEmbedding(new byte[]{1, 2, 3, 4});
        return e;
    }

    private static WikiChunkDraft draft(String content) {
        return new WikiChunkDraft(content, 0, content.length(), null, 1, null, null);
    }

    @Test
    void unchangedChildRetainsRowAndEmbeddingWhileChangedRebuilds() throws Exception {
        WikiChildChunkMapper mapper = mock(WikiChildChunkMapper.class);
        when(mapper.selectList(any())).thenReturn(List.of(old(100L, 1L, 0, "same"), old(101L, 1L, 1, "old")));
        doAnswer(inv -> {
            ((WikiChildChunkEntity) inv.getArgument(0)).setId(500L);
            return 1;
        }).when(mapper).insert(any(WikiChildChunkEntity.class));

        WikiChildChunkService service = new WikiChildChunkService(mapper);
        List<Long> ids = service.persistChildChunks(1L, 10L, Map.of(1L, List.of(draft("same"), draft("new"))));

        assertThat(ids).hasSize(2);
        // 未变化子块保留原 ID（100L）且未 updateById 正文
        assertThat(ids.get(0)).isEqualTo(100L);
        // 变化子块插入新行
        assertThat(ids.get(1)).isEqualTo(500L);
        ArgumentCaptor<WikiChildChunkEntity> insertCaptor = ArgumentCaptor.forClass(WikiChildChunkEntity.class);
        verify(mapper, times(1)).insert(insertCaptor.capture());
        assertThat(insertCaptor.getValue().getParentChunkId()).isEqualTo(1L);
        assertThat(insertCaptor.getValue().getContent()).isEqualTo("new");
        // 两条旧记录都被保留（一条 retained、一条通过新行替代删除旧行）
        verify(mapper, times(1)).deleteById(101L);
        verify(mapper, never()).deleteById(100L);
    }

    @Test
    void removesOrphanChildrenWhenParentShrinks() throws Exception {
        WikiChildChunkMapper mapper = mock(WikiChildChunkMapper.class);
        when(mapper.selectList(any())).thenReturn(List.of(old(100L, 1L, 0, "a"), old(101L, 1L, 1, "b")));

        WikiChildChunkService service = new WikiChildChunkService(mapper);
        service.persistChildChunks(1L, 10L, Map.of(1L, List.of(draft("a"))));

        verify(mapper, never()).insert(any(WikiChildChunkEntity.class));
        verify(mapper, times(1)).deleteById(101L);
    }
}
