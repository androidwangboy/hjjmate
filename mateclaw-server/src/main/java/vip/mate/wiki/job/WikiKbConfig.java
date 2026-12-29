package vip.mate.wiki.job;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * RFC-030: Per-KB processing configuration POJO, deserialized from
 * {@link vip.mate.wiki.model.WikiKnowledgeBaseEntity#getConfigContent()}.
 */
@Data
public class WikiKbConfig {

    /**
     * RFC-051: ingest pipeline mode for this KB. {@code "lazy"} skips page
     * generation on upload (chunk + embed only); {@code "eager"} runs the
     * legacy heavy ingest pipeline. {@code null} means caller should apply
     * its own default. PR-1a only adds the field; the lazy branch lands
     * in PR-1b.
     */
    private String ingestMode;

    /**
     * RFC-051: KB-level default chat model. Used by routing as the
     * intermediate fallback between {@link #stepModels} and the system
     * default. {@code null} means the caller should fall through to the
     * system default. The frontend already writes this field; before
     * PR-1a it had no Java field to deserialize into and was silently
     * dropped.
     */
    private Long wikiDefaultModelId;

    /**
     * KB-level lightweight chat model for the cheap, high-volume steps
     * (route / enrich / summary / entity extraction). When set, those steps
     * run on this cheaper model instead of the KB/system default, cutting token
     * spend without touching page generation quality. {@code null} falls back to
     * the system-level light model, then to normal routing. Strong steps
     * (create_page / merge_page) ignore this field.
     */
    private Long wikiLightModelId;

    /** Per-step model overrides: "heavy_ingest.create_page" → modelId */
    private Map<String, Long> stepModels;

    /** Global fallback model chain for all steps in this KB */
    private List<Long> fallbackModelIds;

    /**
     * RFC-051 PR-6b follow-up: per-KB opt-in for structured route output.
     * <p>
     * Different KBs run different chat models — DashScope and Anthropic
     * follow the format hint reliably; weaker locally-served Ollama models
     * may not. Keeping the flag per-KB lets users flip it where it pays
     * off. {@code null} (the common case) falls back to
     * {@link vip.mate.wiki.WikiProperties#isUseStructuredRoute()}.
     */
    private Boolean useStructuredRoute;

    /**
     * KB-level default read policy applied when an agent has no
     * {@code mate_wiki_agent_page_type_permission} rows for this KB.
     * {@code "allow_all"} (the default when {@code null}) keeps existing
     * behaviour — every agent reads every pageType. {@code "deny_all"} flips
     * the default closed so a professional KB can require each readable
     * pageType to be granted explicitly per agent.
     */
    private String defaultReadPolicy;

    /**
     * Opt-in for entity-level knowledge graph extraction on this KB. When
     * {@code true}, an extraction pass runs after ingest/embedding to pull
     * named entities (person, organization, location, ...) and their
     * relations from source chunks into the {@code mate_wiki_entity*} tables.
     * {@code null} or {@code false} keeps the legacy behaviour (page graph
     * only). Off by default because extraction adds LLM calls per chunk.
     */
    private Boolean entityExtractionEnabled;

    /**
     * Optional whitelist of entity types to extract, e.g.
     * {@code ["person","organization","location"]}. {@code null} or empty
     * lets the extractor use its built-in default type set.
     */
    private List<String> entityTypes;

    /**
     * Optional closed relation schema: a whitelist of
     * (subjectType, predicate, objectType) triples. When non-empty,
     * extraction is constrained to only these relations instead of freely
     * inferring arbitrary ones, which keeps the resulting graph focused on
     * the handful of relationships a KB actually cares about instead of
     * diluting it with incidental entities. {@code null} or empty keeps the
     * legacy open-vocabulary behaviour.
     */
    private List<RelationSchemaEntry> relationSchema;

    /** One allowed relation triple in {@link #relationSchema}. */
    @Data
    public static class RelationSchemaEntry {
        private String subjectType;
        private String predicate;
        private String objectType;
    }

    /**
     * 父子分段索引策略（参照 dify doc_form）：{@code "generic"} 走现有单层 chunk
     * 路线（路线 1）；{@code "parent_child"} 走「父块作上下文、子块作检索」路线（路线 2）。
     * {@code null} 时回退到全局 {@code mate.wiki.chunk-strategy} 默认（默认 generic）。
     */
    // 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：新增 KB 级父子分段策略开关；代码来源：AI生成
    private String chunkStrategy;

    // 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：支持 KB 级覆盖父/子块切分尺寸，供前端配置开关使用；代码来源：AI生成
    /** 父子分段：KB 级父块最大字符数覆盖；null 时使用全局 mate.wiki.parent-chunk-size。 */
    private Integer parentChunkSize;

    /** 父子分段：KB 级子块最大字符数覆盖；null 时使用全局 mate.wiki.child-chunk-size。 */
    private Integer childChunkSize;

    // 修改人:祝奔；时间：2026-12-28T10:57:45.704Z；修改原因/内容：新增 KB 级父/子分隔符与分段合并开关；代码来源：AI生成
    /** 父块分隔符（如 \n\n）；null 用全局默认，空串表示不按分隔符切 */
    private String parentSeparator;

    /** 子块分隔符（如 \n）；null 用全局默认，空串表示不按分隔符切 */
    private String childSeparator;

    /** 是否合并相邻分段至块大小上限；null 用全局默认（true） */
    private Boolean mergeSegments;

    // 修改人:祝奔；时间：2026-12-29T08:16:32.000Z；修改原因/内容：KB 级支持标题分组父块切分开关与标题最大字符数；代码来源：AI生成
    /** 是否启用标题分组父块切分；null 用全局默认（false） */
    private Boolean parentHeadingGroup;

    /** 标题分组模式下的标题行最大字符数；null 用全局默认 */
    private Integer parentHeadingMaxChars;
}
