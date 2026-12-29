package vip.mate.wiki.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import vip.mate.wiki.model.WikiChildChunkEntity;

/**
 * Wiki 子块数据访问层（父子分段，参照 dify 两表法）
 *
 * @author MateClaw Team
 */
// 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：新增子块 Mapper，由 @MapperScan("vip.mate.**.repository") 自动注册；代码来源：AI生成
@Mapper
public interface WikiChildChunkMapper extends BaseMapper<WikiChildChunkEntity> {
}
