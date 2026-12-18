package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T03:02:00.000Z；修改原因/内容：第7步提供节点静态 JSON 工具入口；代码来源：AI生成

import com.fasterxml.jackson.databind.ObjectMapper;

/** 节点内静态 JSON 解析使用的共享 ObjectMapper。 */
public final class ObjectMapperHolder {

    public static final ObjectMapper MAPPER = new ObjectMapper();

    private ObjectMapperHolder() {
    }
}
