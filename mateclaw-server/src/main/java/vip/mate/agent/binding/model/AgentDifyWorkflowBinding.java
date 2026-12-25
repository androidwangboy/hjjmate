package vip.mate.agent.binding.model;

// 修改人:祝奔；时间：2026-12-25T01:45:09.264Z；修改原因/内容：新增专家与 Dify 工作流单选绑定实体；代码来源：AI生成

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Agent ↔ Dify 工作流单选绑定关系。
 * <p>
 * 一个专家最多绑定一个 Dify 工作流（由 uk_agent_dify_workflow_agent(agent_id, deleted)
 * 唯一索引保证），绑定后该专家获得调用该工作流的单一工具。
 */
@Data
@TableName("mate_agent_dify_workflow")
public class AgentDifyWorkflowBinding {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long agentId;
    private Long workflowId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
    private Integer deleted;
}
