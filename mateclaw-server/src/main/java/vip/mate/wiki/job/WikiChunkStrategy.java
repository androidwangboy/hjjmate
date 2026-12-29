package vip.mate.wiki.job;

import com.fasterxml.jackson.databind.ObjectMapper;
import vip.mate.wiki.model.WikiKnowledgeBaseEntity;

/**
 * 知识库分段策略解析（参照 dify 的 doc_form 开关）。
 * <p>
 * {@code generic} 为路线 1（单层 chunk）；{@code parent_child} 为路线 2
 * （子块检索、父块上下文）。优先级：KB 配置 {@code chunkStrategy} &gt; 全局
 * {@code mate.wiki.chunk-strategy} &gt; generic。处理、嵌入、检索三条链路共用
 * 本类，保证口径一致且不会产生循环依赖。
 *
 * @author MateClaw Team
 */
// 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：新增父子分段策略解析工具类，统一处理/嵌入/检索口径；代码来源：AI生成
public final class WikiChunkStrategy {

    public static final String GENERIC = "generic";
    public static final String PARENT_CHILD = "parent_child";

    private static final ObjectMapper FALLBACK_MAPPER = new ObjectMapper();

    private WikiChunkStrategy() {
    }

    /** 解析 KB 的生效分段策略，非法值回退到 generic。 */
    public static String resolve(ObjectMapper objectMapper, WikiKnowledgeBaseEntity kb, String defaultStrategy) {
        String fallback = normalize(defaultStrategy);
        if (kb == null || kb.getConfigContent() == null) return fallback;
        try {
            // 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：非 Spring 直接实例化时 objectMapper 可能为 null，使用兜底解析器；代码来源：AI生成
            ObjectMapper mapper = objectMapper != null ? objectMapper : FALLBACK_MAPPER;
            WikiKbConfig config = WikiKbConfigParser.parse(mapper, kb.getConfigContent());
            if (config != null && config.getChunkStrategy() != null && !config.getChunkStrategy().isBlank()) {
                return normalize(config.getChunkStrategy());
            }
        } catch (RuntimeException ignored) {
            // 解析失败回退全局默认，不阻塞摄入
        }
        return fallback;
    }

    public static boolean isParentChild(String strategy) {
        return PARENT_CHILD.equalsIgnoreCase(strategy);
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) return GENERIC;
        String v = value.trim().toLowerCase(java.util.Locale.ROOT).replace('-', '_');
        return PARENT_CHILD.equals(v) ? PARENT_CHILD : GENERIC;
    }
}
