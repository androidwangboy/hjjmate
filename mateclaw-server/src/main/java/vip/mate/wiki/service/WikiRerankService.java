package vip.mate.wiki.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import vip.mate.llm.model.ModelConfigEntity;
import vip.mate.llm.rerank.RerankService;
import vip.mate.llm.service.ModelConfigService;
import vip.mate.system.model.SystemSettingEntity;
import vip.mate.system.repository.SystemSettingMapper;
import vip.mate.wiki.model.WikiKnowledgeBaseEntity;

import java.util.List;

/**
 * 知识库检索的重排序模型解析与调用服务。
 * <p>
 * 解析优先级：
 * <ol>
 *   <li>知识库绑定的 {@code rerankModelId}</li>
 *   <li>系统默认 Rerank 模型（mate_system_setting: {@code rerank.default.model.id}）</li>
 *   <li>均未配置时返回 null，上层保持原有排序（rerank 为显式开启能力，不随机选取模型避免额外计费）</li>
 * </ol>
 */
// 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：新增知识库重排序解析服务，支持 KB 绑定与系统默认 Rerank 模型；代码来源：AI生成
@Slf4j
@Service
@RequiredArgsConstructor
public class WikiRerankService {

    public static final String SYSTEM_SETTING_DEFAULT_RERANK_ID = "rerank.default.model.id";

    private final RerankService rerankService;
    private final ModelConfigService modelConfigService;
    private final WikiKnowledgeBaseService kbService;
    private final SystemSettingMapper systemSettingMapper;

    public ModelConfigEntity resolveModel(Long kbId) {
        if (kbId != null) {
            try {
                WikiKnowledgeBaseEntity kb = kbService.getById(kbId);
                if (kb != null && kb.getRerankModelId() != null) {
                    ModelConfigEntity bound = findUsableRerankModel(kb.getRerankModelId());
                    if (bound != null) {
                        return bound;
                    }
                    log.warn("[WikiRerank] KB {} bound rerank model {} unusable, trying system default",
                            kbId, kb.getRerankModelId());
                }
            } catch (Exception e) {
                log.debug("[WikiRerank] KB binding resolve failed for kbId={}: {}", kbId, e.getMessage());
            }
        }

        Long defaultId = readSystemDefaultRerankId();
        if (defaultId != null) {
            ModelConfigEntity model = findUsableRerankModel(defaultId);
            if (model != null) {
                return model;
            }
            log.warn("[WikiRerank] System default rerank model {} is unusable", defaultId);
        }
        return null;
    }

    /**
     * 执行重排序；未配置可用 rerank 模型时返回 {@code null}，调用方保留原始排序。
     */
    public List<RerankService.RerankResult> rerank(Long kbId, String query, List<String> documents, int topN) {
        ModelConfigEntity model = resolveModel(kbId);
        if (model == null) {
            return null;
        }
        return rerankService.rerank(model, query, documents, topN);
    }

    private ModelConfigEntity findUsableRerankModel(Long id) {
        try {
            ModelConfigEntity model = modelConfigService.getModel(id);
            if (model == null || !Boolean.TRUE.equals(model.getEnabled())) return null;
            return "rerank".equals(model.getModelType()) ? model : null;
        } catch (Exception e) {
            return null;
        }
    }

    private Long readSystemDefaultRerankId() {
        try {
            SystemSettingEntity entity = systemSettingMapper.selectOne(
                    new LambdaQueryWrapper<SystemSettingEntity>()
                            .eq(SystemSettingEntity::getSettingKey, SYSTEM_SETTING_DEFAULT_RERANK_ID)
                            .last("LIMIT 1"));
            if (entity == null || entity.getSettingValue() == null || entity.getSettingValue().isBlank()) {
                return null;
            }
            return Long.valueOf(entity.getSettingValue().trim());
        } catch (Exception e) {
            return null;
        }
    }
}
