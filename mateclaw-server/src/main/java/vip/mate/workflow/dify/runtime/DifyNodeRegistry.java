package vip.mate.workflow.dify.runtime;

// 修改人:祝奔；时间：2026-12-09T02:34:22.208Z；修改原因/内容：第5步实现节点注册表；代码来源：AI生成

import java.util.LinkedHashMap;
import java.util.Map;

/** 节点类型到实现的注册表；未注册类型在编译期显式报错。 */
public class DifyNodeRegistry {

    private final Map<String, DifyNode> nodes = new LinkedHashMap<>();

    public void register(DifyNode node) {
        nodes.put(node.type(), node);
    }

    public DifyNode get(String type) {
        DifyNode node = nodes.get(type);
        if (node == null) {
            throw new IllegalArgumentException("未注册的节点类型: " + type);
        }
        return node;
    }

    public boolean supports(String type) {
        return nodes.containsKey(type);
    }
}
