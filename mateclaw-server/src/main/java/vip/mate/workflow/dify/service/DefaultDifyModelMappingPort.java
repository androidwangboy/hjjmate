package vip.mate.workflow.dify.service;

// 修改人:祝奔；时间：2026-12-09T02:06:19.635Z；修改原因/内容：第3步实现模型映射解析：精确匹配→同 provider 默认模型→空；代码来源：AI生成

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vip.mate.llm.model.ModelConfigEntity;
import vip.mate.llm.service.ModelConfigService;
import vip.mate.workflow.dify.model.DifyModelMappingEntity;
import vip.mate.workflow.dify.repository.DifyModelMappingMapper;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class DefaultDifyModelMappingPort implements DifyModelMappingPort {

    private final DifyModelMappingMapper mappingMapper;
    private final ModelConfigService modelConfigService;

    @Override
    public Optional<ResolvedModel> resolve(long workspaceId, String difyProvider, String difyModel) {
        if (difyProvider == null || difyProvider.isBlank()) {
            return Optional.empty();
        }

        /* DifyModelMappingEntity exact = mappingMapper.selectOne(
                new LambdaQueryWrapper<DifyModelMappingEntity>()
                        .eq(DifyModelMappingEntity::getWorkspaceId, workspaceId)
                        .eq(DifyModelMappingEntity::getDifyProvider, difyProvider)
                        .eq(DifyModelMappingEntity::getDifyModel, difyModel == null ? "" : difyModel));
        if (exact != null) {
            return Optional.of(new ResolvedModel(exact.getProviderId(), exact.getModelId()));
        }

        List<DifyModelMappingEntity> byProvider = mappingMapper.selectList(
                new LambdaQueryWrapper<DifyModelMappingEntity>()
                        .eq(DifyModelMappingEntity::getWorkspaceId, workspaceId)
                        .eq(DifyModelMappingEntity::getDifyProvider, difyProvider)
                        .orderByAsc(DifyModelMappingEntity::getPriority)
                        .last("LIMIT 1"));
        if (byProvider.isEmpty()) {
            return Optional.empty();
        }

        String providerId = byProvider.get(0).getProviderId();
        ModelConfigEntity defaultModel = modelConfigService.getPrimaryChatModelByProvider(providerId);
        if (defaultModel == null || defaultModel.getId() == null) {
            return Optional.empty();
        } */
        ModelConfigEntity defaultModel = modelConfigService.getPrimaryChatModelByProvider(difyProvider, difyModel);
        if (defaultModel == null || defaultModel.getId() == null) {
            return Optional.empty();
        }
        return Optional.of(new ResolvedModel(difyProvider, defaultModel.getId()));
    }
}
