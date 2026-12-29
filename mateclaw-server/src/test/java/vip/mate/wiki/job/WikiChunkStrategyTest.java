package vip.mate.wiki.job;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import vip.mate.wiki.model.WikiKnowledgeBaseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * WikiChunkStrategy 单元测试：覆盖路线 1（generic）与路线 2（parent_child）解析优先级。
 */
// 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：新增分段策略解析单元测试；代码来源：AI生成
class WikiChunkStrategyTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private WikiKnowledgeBaseEntity kbWithConfig(String config) {
        WikiKnowledgeBaseEntity kb = new WikiKnowledgeBaseEntity();
        kb.setConfigContent(config);
        return kb;
    }

    @Test
    void defaultsToGenericWhenNoConfig() {
        assertThat(WikiChunkStrategy.resolve(objectMapper, kbWithConfig(null), "generic"))
                .isEqualTo(WikiChunkStrategy.GENERIC);
        assertThat(WikiChunkStrategy.resolve(objectMapper, kbWithConfig("{}"), null))
                .isEqualTo(WikiChunkStrategy.GENERIC);
    }

    @Test
    void kbConfigOverridesGlobalDefault() {
        assertThat(WikiChunkStrategy.resolve(objectMapper,
                kbWithConfig("{\"chunkStrategy\":\"parent_child\"}"), "generic"))
                .isEqualTo(WikiChunkStrategy.PARENT_CHILD);
        assertThat(WikiChunkStrategy.resolve(objectMapper,
                kbWithConfig("{\"chunkStrategy\":\"generic\"}"), "parent_child"))
                .isEqualTo(WikiChunkStrategy.GENERIC);
    }

    @Test
    void frontmatterConfigSupportedAndInvalidFallsBackToGlobal() {
        String fm = "---\nchunkStrategy: parent-child\n---\n正文";
        assertThat(WikiChunkStrategy.resolve(objectMapper, kbWithConfig(fm), "generic"))
                .isEqualTo(WikiChunkStrategy.PARENT_CHILD);
        assertThat(WikiChunkStrategy.resolve(objectMapper,
                kbWithConfig("{\"chunkStrategy\":\"unknown\"}"), "parent_child"))
                .isEqualTo(WikiChunkStrategy.GENERIC);
        assertThat(WikiChunkStrategy.resolve(objectMapper, kbWithConfig("{}"), "parent_child"))
                .isEqualTo(WikiChunkStrategy.PARENT_CHILD);
    }
}
