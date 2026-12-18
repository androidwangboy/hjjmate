package vip.mate.workflow.dify.model;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 暂停恢复状态实体；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：扩展为人工审批暂停实体，新增凭证、审批人、决策、产物/引擎快照引用与工作区字段；代码来源：AI生成

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 暂停恢复状态：一次运行在一个人工审批节点上暂停时落一行，凭证唯一且可幂等结算。
 * stateJson 保留原字段语义，存放审批节点摘要；引擎断点快照走 engineStateRef。
 */
@Data
@TableName("mate_dify_pause_state")
public class DifyPauseStateEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long runId;

    private String nodeId;

    @TableField(value = "state_json", updateStrategy = FieldStrategy.ALWAYS)
    private String stateJson;

    private Long workflowId;

    private Long workspaceId;

    /** 随机凭证，审批接口据此幂等结算，避免跨运行猜测 id。 */
    private String pauseToken;

    /** 指定审批人用户名；为空表示工作区内具备审批角色的任意用户。 */
    private String approver;

    /** PENDING / APPROVED / REJECTED / CANCELLED。 */
    private String status;

    /** APPROVE / REJECT；与分支 handle 对齐的语义值。 */
    private String decision;

    private String decidedBy;

    // 修改人:祝奔；时间：2026-12-15T03:40:00.000Z；修改原因/内容：映射重命名后的审批意见列，规避 comment 保留字；代码来源：AI生成
    @TableField("approval_comment")
    private String comment;

    /** 待审产物 JSON 在 PayloadStore 中的引用。 */
    private String productRef;

    /** 引擎断点快照在 PayloadStore 中的引用。 */
    private String engineStateRef;

    private String nodeTitle;

    private LocalDateTime pausedAt;

    private LocalDateTime resumedAt;

    private LocalDateTime resumeDeadline;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
