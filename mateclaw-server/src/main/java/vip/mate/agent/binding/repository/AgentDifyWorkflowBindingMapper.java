package vip.mate.agent.binding.repository;

// 修改人:祝奔；时间：2026-12-25T01:45:09.264Z；修改原因/内容：新增专家与 Dify 工作流单选绑定 Mapper；代码来源：AI生成

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import vip.mate.agent.binding.model.AgentDifyWorkflowBinding;

@Mapper
public interface AgentDifyWorkflowBindingMapper extends BaseMapper<AgentDifyWorkflowBinding> {
}
