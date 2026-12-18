package vip.mate.workflow.dify.model;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 节点执行记录实体；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T01:55:41.252Z；修改原因/内容：补齐 TableField 导入以修复编译错误；代码来源：AI生成

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 每个节点的输入、输出、状态与耗时；iteration 子图节点通过 iterationIndex 关联到迭代项。 */
@Data
@TableName("mate_dify_node_execution")
public class DifyNodeExecutionEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long runId;

    private String nodeId;

    private String nodeType;

    private Integer iterationIndex;

    private String status;

    private String inputJson;

    private String outputJson;

    private String errorMessage;

    private Long elapsedMs;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
