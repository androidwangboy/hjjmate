package vip.mate.workflow.dify.repository;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 工作流 Mapper；代码来源：AI生成

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import vip.mate.workflow.dify.model.DifyWorkflowEntity;

@Mapper
public interface DifyWorkflowMapper extends BaseMapper<DifyWorkflowEntity> {

    // 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：发布时行锁工作流行，保证并发发布的修订号单调递增；代码来源：AI生成
    /** 发布事务内行锁读取，避免并发发布生成重复修订号。 */
    @Select("SELECT * FROM mate_dify_workflow WHERE id = #{id} FOR UPDATE")
    DifyWorkflowEntity selectByIdForUpdate(@Param("id") long id);
}
