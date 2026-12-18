package vip.mate.workflow.dify.repository;

// 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 节点执行记录 Mapper；代码来源：AI生成

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import vip.mate.workflow.dify.model.DifyNodeExecutionEntity;

@Mapper
public interface DifyNodeExecutionMapper extends BaseMapper<DifyNodeExecutionEntity> {
}
