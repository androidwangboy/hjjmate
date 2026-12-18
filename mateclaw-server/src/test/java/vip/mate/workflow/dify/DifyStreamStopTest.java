package vip.mate.workflow.dify;

// 修改人:祝奔；时间：2026-12-15T01:19:59.000Z；修改原因/内容：新增流式停止单测，验证停止信号到达后慢流被立即取消、图运行及时结束；代码来源：AI生成

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import vip.mate.workflow.dify.runtime.DifyAgentPort;
import vip.mate.workflow.dify.runtime.DifyGraphConfig;
import vip.mate.workflow.dify.runtime.DifyGraphEngine;
import vip.mate.workflow.dify.runtime.DifyHttpPort;
import vip.mate.workflow.dify.runtime.DifyKnowledgeRetrievalPort;
import vip.mate.workflow.dify.runtime.DifyLlmPort;
import vip.mate.workflow.dify.runtime.DifyNodeRegistry;
import vip.mate.workflow.dify.runtime.DifyRunResult;
import vip.mate.workflow.dify.runtime.DifyVariablePool;
import vip.mate.workflow.dify.runtime.nodes.DifyNodeRegistries;
import vip.mate.workflow.dify.service.DifyModelMappingPort;
import vip.mate.workflow.dify.stream.DifyNodeEventSink;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** 验证 LLM/专家流式链在停止信号到达时即时取消上游并结束运行。 */
class DifyStreamStopTest {

    private ObjectMapper objectMapper;
    private DifyVariablePool pool;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        pool = new DifyVariablePool(objectMapper);
    }

    @Test
    void agentStreamIsCancelledImmediatelyOnStopSignal() throws Exception {
        Sinks.Empty<Void> stopSink = Sinks.empty();
        AtomicBoolean stopRequested = new AtomicBoolean(false);
        AtomicBoolean upstreamCancelled = new AtomicBoolean(false);
        AtomicReference<Throwable> stopError = new AtomicReference<>();
        CountDownLatch subscribed = new CountDownLatch(1);

        DifyNodeEventSink sink = new DifyNodeEventSink() {
            @Override public void nodeStart(String nodeId, String nodeType, String title) { }
            @Override public boolean isStopRequested() { return stopRequested.get(); }
            @Override public Mono<Void> stopSignal() { return stopSink.asMono(); }
        };

        // 不打桩默认 chatStream 的端口：用流式实现返回永续增量，并监听取消。
        DifyAgentPort slowPort = new DifyAgentPort() {
            @Override
            public AgentReply chat(long agentId, String prompt, String conversationId, Long workspaceId) {
                return new AgentReply("", "", Map.of());
            }

            @Override
            public Flux<AgentDelta> chatStream(long agentId, String prompt, String conversationId,
                                               AgentCallContext callContext) {
                return Flux.interval(Duration.ofMillis(20))
                        .doOnSubscribe(s -> subscribed.countDown())
                        .map(i -> AgentDelta.content("chunk-" + i))
                        .doOnCancel(() -> upstreamCancelled.set(true));
            }
        };

        JsonNode graph = objectMapper.readTree("""
                {
                  "nodes": [
                    {"id":"start-1","data":{"type":"start","title":"Start"}},
                    {"id":"agent-1","data":{"type":"agent","title":"Expert",
                      "agent_id":"12","prompt":"hello","output_format":"text"}},
                    {"id":"end-1","data":{"type":"end","title":"End",
                      "outputs":[{"variable":"output","value_selector":["agent-1","text"]}]}}
                  ],
                  "edges": [
                    {"id":"e1","source":"start-1","target":"agent-1","sourceHandle":"source","targetHandle":"target"},
                    {"id":"e2","source":"agent-1","target":"end-1","sourceHandle":"source","targetHandle":"target"}
                  ]
                }
                """);

        DifyGraphEngine engine = new DifyGraphEngine(graph, registry(slowPort), pool, objectMapper,
                new DifyGraphConfig(4, 0L, 1000), 1L, null, 42L, null, sink, null, null);

        Thread worker = new Thread(() -> {
            try {
                engine.run();
            } catch (Throwable t) {
                stopError.compareAndSet(null, t);
            }
        }, "dify-stream-stop-test");
        worker.setDaemon(true);
        worker.start();

        assertTrue(subscribed.await(5, TimeUnit.SECONDS), "专家节点未进入流式调用");
        stopRequested.set(true);
        stopSink.tryEmitEmpty();

        worker.join(5000);
        assertFalse(worker.isAlive(), "停止信号后运行未及时结束");
        assertNull(stopError.get(), "运行异常: " + stopError.get());
        assertTrue(upstreamCancelled.get(), "上游订阅未被取消");
    }

    @Test
    void llmStreamIsCancelledImmediatelyOnStopSignal() throws Exception {
        Sinks.Empty<Void> stopSink = Sinks.empty();
        AtomicBoolean stopRequested = new AtomicBoolean(false);
        AtomicBoolean upstreamCancelled = new AtomicBoolean(false);
        AtomicReference<Throwable> stopError = new AtomicReference<>();
        CountDownLatch subscribed = new CountDownLatch(1);

        DifyNodeEventSink sink = new DifyNodeEventSink() {
            @Override public void nodeStart(String nodeId, String nodeType, String title) { }
            @Override public boolean isStopRequested() { return stopRequested.get(); }
            @Override public Mono<Void> stopSignal() { return stopSink.asMono(); }
        };

        DifyLlmPort slowLlm = new DifyLlmPort() {
            @Override
            public String chat(String providerId, Long modelId, java.util.List<ChatMessage> messages,
                               Map<String, Object> params) {
                return "";
            }

            @Override
            public Flux<String> chatStream(String providerId, Long modelId, java.util.List<ChatMessage> messages,
                                           Map<String, Object> params) {
                return Flux.interval(Duration.ofMillis(20))
                        .doOnSubscribe(s -> subscribed.countDown())
                        .map(i -> "chunk-" + i)
                        .doOnCancel(() -> upstreamCancelled.set(true));
            }
        };

        DifyModelMappingPort mapping = (workspaceId, provider, model) ->
                Optional.of(new DifyModelMappingPort.ResolvedModel("p", 1L));

        JsonNode graph = objectMapper.readTree("""
                {
                  "nodes": [
                    {"id":"start-1","data":{"type":"start","title":"Start"}},
                    {"id":"llm-1","data":{"type":"llm","title":"LLM",
                      "model":{"provider":"p","name":"m"},
                      "prompt_template":[{"role":"user","text":"hello"}]}},
                    {"id":"end-1","data":{"type":"end","title":"End",
                      "outputs":[{"variable":"output","value_selector":["llm-1","text"]}]}}
                  ],
                  "edges": [
                    {"id":"e1","source":"start-1","target":"llm-1","sourceHandle":"source","targetHandle":"target"},
                    {"id":"e2","source":"llm-1","target":"end-1","sourceHandle":"source","targetHandle":"target"}
                  ]
                }
                """);

        DifyNodeRegistry registry = DifyNodeRegistries.full(
                slowLlm,
                mapping,
                request -> new DifyHttpPort.Response(200, "{}", Map.of()),
                (language, code, inputs, timeout) -> objectMapper.createObjectNode(),
                (id, prompt, conv, ws) -> new DifyAgentPort.AgentReply("", "", Map.of()),
                request -> new DifyKnowledgeRetrievalPort.RetrievalResult(java.util.List.of()));

        DifyGraphEngine engine = new DifyGraphEngine(graph, registry, pool, objectMapper,
                new DifyGraphConfig(4, 0L, 1000), 2L, null, 42L, null, sink, null, null);

        Thread worker = new Thread(() -> {
            try {
                engine.run();
            } catch (Throwable t) {
                stopError.compareAndSet(null, t);
            }
        }, "dify-llm-stop-test");
        worker.setDaemon(true);
        worker.start();

        assertTrue(subscribed.await(5, TimeUnit.SECONDS), "LLM 节点未进入流式调用");
        stopRequested.set(true);
        stopSink.tryEmitEmpty();

        worker.join(5000);
        assertFalse(worker.isAlive(), "停止信号后运行未及时结束");
        assertNull(stopError.get(), "运行异常: " + stopError.get());
        assertTrue(upstreamCancelled.get(), "上游订阅未被取消");
    }

    private DifyNodeRegistry registry(DifyAgentPort agentPort) {
        return DifyNodeRegistries.full(
                (providerId, modelId, messages, params) -> "",
                (DifyModelMappingPort) (workspaceId, provider, model) -> Optional.empty(),
                request -> new DifyHttpPort.Response(200, "{}", Map.of()),
                (language, code, inputs, timeout) -> objectMapper.createObjectNode(),
                agentPort,
                request -> new DifyKnowledgeRetrievalPort.RetrievalResult(java.util.List.of()));
    }
}
