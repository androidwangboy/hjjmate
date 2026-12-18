package vip.mate.workflow.dify.model;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 发布快照实体；代码来源：AI生成

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 发布后不可变的图快照；导出统一为 dslVersion=0.6.0。 */
@Data
@TableName("mate_dify_workflow_revision")
public class DifyWorkflowRevisionEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long workflowId;

    private Integer revision;

    private String graphJson;

    private String featuresJson;

    private String environmentVariablesJson;

    /** advanced-chat 会话变量定义。 */
    private String conversationVariablesJson;

    private String dslVersion;

    private String importedDslVersion;

    private Long publishedBy;

    // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：发布修订增加发布说明字段；代码来源：AI生成
    /** 发布时填写的说明，可为空。 */
    private String publishedNote;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
