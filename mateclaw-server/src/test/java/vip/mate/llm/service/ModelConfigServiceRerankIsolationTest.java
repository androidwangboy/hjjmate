package vip.mate.llm.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import vip.mate.exception.MateClawException;
import vip.mate.llm.model.ModelConfigEntity;
import vip.mate.llm.repository.ModelConfigMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：验证 rerank 模型保存类型与对话默认模型隔离逻辑；代码来源：AI生成
@ExtendWith(MockitoExtension.class)
class ModelConfigServiceRerankIsolationTest {

    @Mock
    private ModelConfigMapper modelConfigMapper;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private ModelCapabilityService modelCapabilityService;

    @Test
    void createRerankModel_forcesIsDefaultFalse() {
        ModelConfigService service = new ModelConfigService(modelConfigMapper, eventPublisher, modelCapabilityService);
        when(modelConfigMapper.selectCount(any())).thenReturn(1L);

        ModelConfigEntity input = new ModelConfigEntity();
        input.setName("BGE Reranker v2 m3");
        input.setProvider("siliconflow-cn");
        input.setModelName("BAAI/bge-reranker-v2-m3");
        input.setModelType("rerank");
        input.setIsDefault(true);

        service.createModel(input);

        ArgumentCaptor<ModelConfigEntity> captor = ArgumentCaptor.forClass(ModelConfigEntity.class);
        verify(modelConfigMapper).insert(captor.capture());
        assertEquals("rerank", captor.getValue().getModelType());
        assertFalse(captor.getValue().getIsDefault());
    }

    @Test
    void addModelToProvider_infersRerankTypeFromModelId() {
        ModelConfigService service = new ModelConfigService(modelConfigMapper, eventPublisher, modelCapabilityService);
        when(modelConfigMapper.selectCount(any())).thenReturn(1L);

        service.addModelToProvider("siliconflow-cn", "BAAI/bge-reranker-v2-m3", null, false);

        ArgumentCaptor<ModelConfigEntity> captor = ArgumentCaptor.forClass(ModelConfigEntity.class);
        verify(modelConfigMapper).insert(captor.capture());
        assertEquals("rerank", captor.getValue().getModelType());
        assertFalse(captor.getValue().getIsDefault());
    }

    @Test
    void setDefaultModel_rejectsRerankModel() {
        ModelConfigService service = new ModelConfigService(modelConfigMapper, eventPublisher, modelCapabilityService);
        ModelConfigEntity rerank = new ModelConfigEntity();
        rerank.setId(9L);
        rerank.setModelType("rerank");
        rerank.setEnabled(true);
        when(modelConfigMapper.selectById(9L)).thenReturn(rerank);

        MateClawException ex = assertThrows(MateClawException.class, () -> service.setDefaultModel(9L));
        assertEquals("err.llm.non_chat_default", ex.getMsgKey());
        verify(modelConfigMapper, never()).updateById(any(ModelConfigEntity.class));
    }

    @Test
    void validateModel_rejectsUnknownModelType() {
        ModelConfigService service = new ModelConfigService(modelConfigMapper, eventPublisher, modelCapabilityService);
        ModelConfigEntity input = new ModelConfigEntity();
        input.setName("bad");
        input.setModelName("bad-model");
        input.setModelType("unknown-type");

        assertThrows(MateClawException.class, () -> service.createModel(input));
    }
}
