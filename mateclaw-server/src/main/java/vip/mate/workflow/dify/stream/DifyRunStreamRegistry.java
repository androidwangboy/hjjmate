package vip.mate.workflow.dify.stream;

// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：新增按 runId 管理的 SSE 注册表，负责 emitter 注册/广播/关闭、事件 id、缓冲回放、心跳与停止信号；代码来源：AI生成

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import vip.mate.channel.web.Utf8SseEmitter;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Dify 流式运行的轻量 SSE 注册表。
 *
 * <p>维度是 runId（而非 chat 的 conversationId），接口形状保持 register/attach/broadcast/complete，
 * 便于将来专家对话直接对接。事件统一在此分配单调 id 并写入缓冲，前端可据此去重和重连回放。
 */
@Component
public class DifyRunStreamRegistry {

    private static final long EMITTER_TIMEOUT_MS = 10 * 60 * 1000L;
    private static final long DONE_RETENTION_MS = 5 * 60 * 1000L;
    private static final long HEARTBEAT_INTERVAL_MS = 15_000L;
    private static final int MAX_BUFFER_SIZE = 20_000;
    // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：C4 新增运行中僵尸态空闲回收阈值，异常未 complete 的运行态超时后释放 buffer 并停止心跳；代码来源：AI生成
    // 取 45 分钟，大于 DifyGraphConfig 的 30 分钟墙钟上限，确保正常运行的节点不会被误判为僵尸。
    private static final long ACTIVE_IDLE_TTL_MS = 45 * 60 * 1000L;

    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<Long, RunState> runs = new ConcurrentHashMap<>();
    private final AtomicLong eventIds = new AtomicLong(System.currentTimeMillis() * 1024L);
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "dify-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    public DifyRunStreamRegistry(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        scheduler.scheduleAtFixedRate(this::heartbeatAll,
                HEARTBEAT_INTERVAL_MS, HEARTBEAT_INTERVAL_MS, TimeUnit.MILLISECONDS);
        scheduler.scheduleAtFixedRate(this::cleanup, 1, 1, TimeUnit.MINUTES);
    }

    private record SseEvent(long id, String name, String json) {
    }

    private static final class RunState {
        private final long runId;
        private final long workflowId;
        private final String mode;
        private final List<SseEmitter> emitters = new ArrayList<>();
        private final List<SseEvent> buffer = new ArrayList<>();
        private final Object lock = new Object();
        private final AtomicBoolean stopRequested = new AtomicBoolean(false);
        // 修改人:祝奔；时间：2026-12-15T01:19:59.000Z；修改原因/内容：新增停止信号源，requestStop 时发射以即时取消流式节点上游订阅；代码来源：AI生成
        private final Sinks.Empty<Void> stopSink = Sinks.empty();
        private volatile boolean done;
        private volatile long doneAt;
        // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：C4 记录最后活动时间，用于识别异常未 complete 的僵尸运行态；代码来源：AI生成
        private volatile long lastActivityAt;

        private RunState(long runId, long workflowId, String mode) {
            this.runId = runId;
            this.workflowId = workflowId;
            this.mode = mode;
            this.lastActivityAt = System.currentTimeMillis();
        }
    }

    /** 注册一次运行并附着首个 emitter；UTF-8 emitter 避免中文乱码。 */
    public SseEmitter register(long runId, long workflowId, String mode) {
        RunState state = runs.compute(runId, (id, existing) ->
                existing == null || existing.done ? new RunState(id, workflowId, mode) : existing);
        SseEmitter emitter = new Utf8SseEmitter(EMITTER_TIMEOUT_MS);
        synchronized (state.lock) {
            state.emitters.add(emitter);
        }
        emitter.onCompletion(() -> detach(state, emitter));
        emitter.onTimeout(() -> {
            detach(state, emitter);
            try {
                emitter.complete();
            } catch (Exception ignored) {
                // 连接可能已关闭，忽略重复 complete
            }
        });
        emitter.onError(error -> detach(state, emitter));
        return emitter;
    }

    /** 重连附着：按 id 回放 lastEventId 之后的缓冲事件。 */
    public boolean attach(long runId, SseEmitter emitter, long lastEventId) {
        RunState state = runs.get(runId);
        if (state == null) {
            return false;
        }
        synchronized (state.lock) {
            for (SseEvent event : state.buffer) {
                if (event.id() <= lastEventId) {
                    continue;
                }
                try {
                    emitter.send(SseEmitter.event().id(Long.toString(event.id()))
                            .name(event.name()).data(event.json()));
                } catch (IOException | IllegalStateException e) {
                    return false;
                }
            }
            state.emitters.add(emitter);
        }
        emitter.onCompletion(() -> detach(state, emitter));
        emitter.onTimeout(emitter::complete);
        emitter.onError(error -> detach(state, emitter));
        return true;
    }

    /** 广播业务事件：统一分配 SSE id 并缓存，供重放与前端去重。 */
    public void broadcast(long runId, String eventName, Object payload) {
        RunState state = runs.get(runId);
        if (state == null) {
            return;
        }
        broadcast(state, eventName, toJson(payload), false);
    }

    private String toJson(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            return "{\"message\":\"serialization_error\"}";
        }
    }

    private void broadcast(RunState state, String eventName, String json, boolean control) {
        // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：C4 业务事件刷新活动时间；心跳(control)不计入，避免僵尸态靠心跳自我续命；代码来源：AI生成
        if (!control) {
            state.lastActivityAt = System.currentTimeMillis();
        }
        long eventId = 0L;
        List<SseEmitter> targets;
        synchronized (state.lock) {
            if (!control) {
                eventId = eventIds.getAndIncrement();
                state.buffer.add(new SseEvent(eventId, eventName, json));
                if (state.buffer.size() > MAX_BUFFER_SIZE) {
                    state.buffer.subList(0, state.buffer.size() - MAX_BUFFER_SIZE).clear();
                }
            }
            targets = new ArrayList<>(state.emitters);
        }
        List<SseEmitter> dead = new ArrayList<>();
        for (SseEmitter emitter : targets) {
            try {
                SseEmitter.SseEventBuilder builder = SseEmitter.event().name(eventName).data(json);
                if (!control) {
                    builder.id(Long.toString(eventId));
                }
                emitter.send(builder);
            } catch (IOException | IllegalStateException e) {
                dead.add(emitter);
            }
        }
        if (!dead.isEmpty()) {
            synchronized (state.lock) {
                state.emitters.removeAll(dead);
            }
        }
    }

    /** 运行结束：停止心跳，短暂延迟后关闭 emitter，缓冲保留供重连回放。 */
    public void complete(long runId) {
        RunState state = runs.get(runId);
        if (state == null) {
            return;
        }
        synchronized (state.lock) {
            if (state.done) {
                return;
            }
            state.done = true;
            state.doneAt = System.currentTimeMillis();
        }
        scheduler.schedule(() -> {
            List<SseEmitter> targets;
            synchronized (state.lock) {
                targets = new ArrayList<>(state.emitters);
            }
            for (SseEmitter emitter : targets) {
                try {
                    emitter.complete();
                } catch (Exception ignored) {
                    // 已关闭的连接忽略
                }
            }
        }, 200, TimeUnit.MILLISECONDS);
    }

    // 修改人:祝奔；时间：2026-12-15T01:19:59.000Z；修改原因/内容：requestStop 同时发射停止信号，使阻塞中的流式节点立即取消上游；代码来源：AI生成
    /** 请求停止运行；置协作式标志并发射停止信号，图引擎边界检查与流式订阅取消双管齐下。 */
    public void requestStop(long runId) {
        RunState state = runs.get(runId);
        if (state != null) {
            state.stopRequested.set(true);
            state.stopSink.tryEmitEmpty();
        }
    }

    public boolean isStopRequested(long runId) {
        RunState state = runs.get(runId);
        return state != null && state.stopRequested.get();
    }

    // 修改人:祝奔；时间：2026-12-15T01:19:59.000Z；修改原因/内容：暴露停止信号供节点 takeUntilOther 监听；无运行态时返回 never；代码来源：AI生成
    /** 停止信号流：供节点在订阅链上 takeUntilOther，收到信号即取消上游。 */
    public Mono<Void> stopSignal(long runId) {
        RunState state = runs.get(runId);
        return state == null ? Mono.never() : state.stopSink.asMono();
    }

    /** 供执行线程使用的事件回调，所有事件均带 nodeId。 */
    public DifyNodeEventSink sink(long runId) {
        return new DifyNodeEventSink() {
            @Override
            public void nodeStart(String nodeId, String nodeType, String title) {
                Map<String, Object> payload = base(nodeId);
                payload.put("nodeType", nodeType);
                payload.put("title", title);
                broadcast(runId, DifyStreamEventNames.NODE_START, payload);
            }

            @Override
            public void nodeComplete(String nodeId, String nodeType, String status, long elapsedMs,
                                     String errorMessage) {
                Map<String, Object> payload = base(nodeId);
                payload.put("nodeType", nodeType);
                payload.put("status", status);
                payload.put("elapsedMs", elapsedMs);
                payload.put("errorMessage", errorMessage);
                broadcast(runId, DifyStreamEventNames.NODE_COMPLETE, payload);
            }

            @Override
            public void contentDelta(String nodeId, String delta) {
                Map<String, Object> payload = base(nodeId);
                payload.put("delta", delta);
                broadcast(runId, DifyStreamEventNames.CONTENT_DELTA, payload);
            }

            @Override
            public void thinkingDelta(String nodeId, String delta) {
                Map<String, Object> payload = base(nodeId);
                payload.put("delta", delta);
                broadcast(runId, DifyStreamEventNames.THINKING_DELTA, payload);
            }

            @Override
            public void event(String nodeId, String eventType, Map<String, Object> data) {
                Map<String, Object> payload = new LinkedHashMap<>();
                if (data != null) {
                    payload.putAll(data);
                }
                payload.put("runId", runId);
                payload.put("nodeId", nodeId);
                broadcast(runId, eventType, payload);
            }

            @Override
            public boolean isStopRequested() {
                return DifyRunStreamRegistry.this.isStopRequested(runId);
            }

            // 修改人:祝奔；时间：2026-12-15T01:19:59.000Z；修改原因/内容：覆写停止信号，转发给当前 runId 的 sink；代码来源：AI生成
            @Override
            public Mono<Void> stopSignal() {
                return DifyRunStreamRegistry.this.stopSignal(runId);
            }

            private Map<String, Object> base(String nodeId) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("runId", runId);
                payload.put("nodeId", nodeId);
                return payload;
            }
        };
    }

    private void detach(RunState state, SseEmitter emitter) {
        synchronized (state.lock) {
            state.emitters.remove(emitter);
        }
    }

    private void heartbeatAll() {
        long now = System.currentTimeMillis();
        for (RunState state : runs.values()) {
            if (state.done) {
                continue;
            }
            // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：C4 僵尸态停止心跳广播，避免长期空转与无意义事件风暴；代码来源：AI生成
            if (now - state.lastActivityAt > ACTIVE_IDLE_TTL_MS) {
                continue;
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("runId", state.runId);
            payload.put("workflowId", state.workflowId);
            payload.put("mode", state.mode);
            payload.put("timestamp", now);
            broadcast(state, DifyStreamEventNames.HEARTBEAT, toJson(payload), true);
        }
    }

    // 修改人:祝奔；时间：2026-12-17T10:32:18.305Z；修改原因/内容：C4 cleanup 同时回收异常未 complete 的僵尸运行态，释放 buffer/emitters 并发射停止信号；代码来源：AI生成
    private void cleanup() {
        long now = System.currentTimeMillis();
        runs.forEach((runId, state) -> {
            boolean expiredDone = state.done && now - state.doneAt > DONE_RETENTION_MS;
            boolean zombieActive = !state.done && now - state.lastActivityAt > ACTIVE_IDLE_TTL_MS;
            if (expiredDone || zombieActive) {
                if (runs.remove(runId, state)) {
                    // 僵尸态可能仍有正在运行的订阅，发射停止信号并释放缓冲/连接，避免资源泄漏。
                    if (zombieActive) {
                        try {
                            state.stopSink.tryEmitEmpty();
                        } catch (Exception ignored) {
                            // 停止信号可能已发射，忽略
                        }
                    }
                    List<SseEmitter> targets;
                    synchronized (state.lock) {
                        targets = new ArrayList<>(state.emitters);
                        state.emitters.clear();
                        state.buffer.clear();
                    }
                    for (SseEmitter emitter : targets) {
                        try {
                            emitter.complete();
                        } catch (Exception ignored) {
                            // 已关闭连接忽略
                        }
                    }
                }
            }
        });
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
    }
}
