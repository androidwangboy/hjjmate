package vip.mate.workflow.dify.model;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 运行实例实体；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T01:55:41.252Z；修改原因/内容：补齐 TableField 导入以修复编译错误；代码来源：AI生成

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** Dify 工作流运行实例，输入/输出正文通过共享 PayloadStore 的 URI 引用。 */
@Data
@TableName("mate_dify_workflow_run")
public class DifyWorkflowRunEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long workflowId;

    private Long revisionId;

    // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：增加运行类型以区分调试运行（草稿）与正式运行（发布快照）；代码来源：AI生成
    /** DEBUG / PUBLISHED。DEBUG 运行没有发布修订，revisionId 为 null。 */
    private String runType;

    // 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：记录运行发起人，供运行记录列表展示调用人；代码来源：AI生成
    private String createdBy;

    private Long workspaceId;

    /** advanced-chat 会话标识，为空表示普通 workflow 运行。 */
    private String conversationId;

    private String state;

    private String mode;

    private String inputRef;

    private String outputRef;

    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：运行记录关联人工审批暂停行；代码来源：AI生成
    /** 当前生效的人工审批暂停行 id；审批结算后清空。 */
    private Long pauseRef;

    private String errorMessage;

    private LocalDateTime startedAt;

    private LocalDateTime completedAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Integer deleted;
}
