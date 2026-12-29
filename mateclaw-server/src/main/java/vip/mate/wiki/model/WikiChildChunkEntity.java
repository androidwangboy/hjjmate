package vip.mate.wiki.model;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Wiki 子块实体（父子分段，参照 dify 两表法）
 * <p>
 * 父块沿用 {@link WikiChunkEntity}（mate_wiki_chunk），子块落在本表。
 * 子块用于向量检索，命中后按 {@code parentChunkId} 回溯父块全文作为上下文；
 * 向量仅写入子块，父块不生成 embedding。
 *
 * @author MateClaw Team
 */
// 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：新增父子分段子块实体，对应 V209 迁移脚本；代码来源：AI生成
@Data
@TableName("mate_wiki_child_chunk")
public class WikiChildChunkEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属知识库 ID */
    private Long kbId;

    /** 来源原始材料 ID */
    private Long rawId;

    /** 所属父块 ID（mate_wiki_chunk.id），对应 dify ChildChunk.segment_id */
    private Long parentChunkId;

    /** 子块在父块内的序号（0-based），对应 dify ChildChunk.position */
    private Integer ordinal;

    /** 子块文本内容 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String content;

    /** 字符数 */
    private Integer charCount;

    /** 在原始文本中的起始偏移 */
    private Integer startOffset;

    /** 在原始文本中的结束偏移 */
    private Integer endOffset;

    /** 内容 SHA-256 哈希（增量对账依据） */
    private String contentHash;

    /** 向量 embedding（float32[] little-endian 序列化） */
    private byte[] embedding;

    /** 生成该 embedding 的模型名称 */
    private String embeddingModel;

    /** 生成该 embedding 的输入格式版本 */
    private String embeddingTextVersion;

    /** 来源页码（PDF/PPTX） */
    private Integer pageNumber;

    /** 预估 token 数 */
    private Integer tokenCount;

    /** 标题路径 */
    private String headerBreadcrumb;

    /** 来源小节标识 */
    private String sourceSection;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private Integer deleted;
}
