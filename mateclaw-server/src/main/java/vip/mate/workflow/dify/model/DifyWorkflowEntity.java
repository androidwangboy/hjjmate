package vip.mate.workflow.dify.model;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 工作流定义实体；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T06:10:54.243Z；修改原因/内容：增加最后修改人字段以支撑工作流列表卡片；代码来源：AI生成

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** Dify 兼容工作流的稳定身份与内联草稿，与现有 mate_workflow 完全隔离。 */
@Data
@TableName("mate_dify_workflow")
public class DifyWorkflowEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long workspaceId;

    private String name;

    private String description;

    // 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：新增图标字段，支持卡片图标编辑与展示；代码来源：AI生成
    /** 卡片图标：emoji / pi:name / http(s) URL；空表示使用名称首字。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String icon;

    /** workflow / advanced-chat。 */
    private String mode;

    @TableField(value = "draft_json", updateStrategy = FieldStrategy.ALWAYS)
    private String draftJson;

    /** 导入时的原始 DSL 版本，如 0.3.1。 */
    private String importedDslVersion;

    // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：增加草稿/已发布状态、未发布修改标记与发布时间，支撑发布隔离与列表展示；代码来源：AI生成
    /** DRAFT / PUBLISHED。 */
    private String status;

    /** 草稿相对当前发布快照是否存在未发布修改：1 有，0 无。 */
    private Integer dirty;

    /** 最近一次发布时间。 */
    private LocalDateTime publishTime;

    /** 当前生效的发布修订 ID；null 表示从未发布。 */
    private Long latestRevisionId;

    private Long createdBy;

    /** 最后一次保存/复制/导入 DSL 的用户名，用于列表卡片展示。 */
    private String updatedBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private Integer deleted;
}
