package vip.mate.workflow.dify.model;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 advanced-chat 会话变量持久化实体；代码来源：AI生成

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** advanced-chat 会话变量运行态，跨 run 保留，供 {{#conversation.xxx#}} 解析。 */
@Data
@TableName("mate_dify_conversation_state")
public class DifyConversationStateEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long workspaceId;

    private Long workflowId;

    private String conversationId;

    private String variableName;

    @TableField(value = "value_json", updateStrategy = FieldStrategy.ALWAYS)
    private String valueJson;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
