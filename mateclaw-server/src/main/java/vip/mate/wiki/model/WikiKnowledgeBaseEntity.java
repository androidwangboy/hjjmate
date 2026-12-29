package vip.mate.wiki.model;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Wiki 知识库实体
 *
 * @author MateClaw Team
 */
@Data
@TableName("mate_wiki_knowledge_base")
public class WikiKnowledgeBaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 知识库名称 */
    private String name;

    /** 描述 */
    private String description;

    /** 关联的 Agent ID（可选） */
    private Long agentId;

    /** Wiki 处理规则配置（WIKI.md 等效物） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String configContent;

    /** 关联的本地目录路径（可选，用于批量扫描导入） */
    private String sourceDirectory;

    /**
     * 是否对该知识库启用自动同步（周期扫描 sourceDirectory）。1=开，0=关。
     * 自动扫描需"全局总闸 mate.wiki.watcher-enabled 开 且 本字段为 1"（AND 语义）；
     * 手动扫描不受此字段影响。
     */
    private Integer watcherEnabled;

    /** 状态：active / processing / error */
    private String status;

    /** Wiki 页面数量 */
    private Integer pageCount;

    /** 原始材料数量 */
    private Integer rawCount;

    /** 所属工作区 ID（默认 1 = default） */
    private Long workspaceId;

    /** Portability: import batch id that created this row (null when not imported). */
    private String importBatch;

    /**
     * 绑定的 Embedding 模型 ID（mate_model_config.id，model_type='embedding'）。
     * <p>
     * NULL = 使用系统默认（mate_system_setting 的 embedding.default.model.id），
     * 再无则取任意 enabled 的 embedding 模型，最终全无则语义搜索降级为不可用。
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long embeddingModelId;

    // 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：知识库新增绑定 Rerank 模型 ID 字段，NULL 表示使用系统默认（未配置则不启用重排序）；代码来源：AI生成
    /**
     * 绑定的 Rerank 模型 ID（mate_model_config.id，model_type='rerank'）。
     * NULL = 使用系统默认（mate_system_setting 的 rerank.default.model.id），再无则不启用重排序。
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long rerankModelId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private Integer deleted;
}
