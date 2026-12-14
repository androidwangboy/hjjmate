package vip.mate.workflow.dify.stream;

// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：新增 Dify 节点事件回调接口，供图引擎与 LLM/专家/answer 节点向 SSE 广播运行态；代码来源：AI生成

import java.util.Map;

/**
 * Dify 运行期节点事件回调。
 *
 * <p>图引擎在节点边界发送 node_start / node_complete；LLM、专家与 answer 节点发送
 * content_delta / thinking_delta；工具与审批等具名事件原样透传，便于后续与 /chat/stream
 * 共用同一套前端事件处理器。
 */
public interface DifyNodeEventSink {

    /** 空实现：同步端点与单测保持原有行为，不发任何事件。 */
    DifyNodeEventSink NOOP = new DifyNodeEventSink() {
        @Override
        public void nodeStart(String nodeId, String nodeType, String title) {
        }

        @Override
        public void nodeComplete(String nodeId, String nodeType, String status, long elapsedMs,
                                 String errorMessage) {
        }
    };

    /** 节点开始执行。title 取画布上的节点标题，缺省为 nodeId。 */
    void nodeStart(String nodeId, String nodeType, String title);

    /** 节点执行结束（含失败与中止路径）。 */
    default void nodeComplete(String nodeId, String nodeType, String status, long elapsedMs,
                              String errorMessage) {
    }

    /** 用户可见正文增量。 */
    default void contentDelta(String nodeId, String delta) {
    }

    /** 思考过程增量。 */
    default void thinkingDelta(String nodeId, String delta) {
    }

    /** 工具/审批等具名事件透传。 */
    default void event(String nodeId, String eventType, Map<String, Object> data) {
    }

    /** 是否收到停止信号；图引擎在波次边界与节点执行前检查。 */
    default boolean isStopRequested() {
        return false;
    }
}
