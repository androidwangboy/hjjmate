package vip.mate.agent.context;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import vip.mate.agent.graph.executor.ToolResultStorage;
import vip.mate.channel.web.ChatStreamTracker;
import vip.mate.config.ConversationWindowProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Move 4 — behavioral tests that would FAIL on the pre-Move-4 code.
 *
 * <p>Pre-Move-4 bugs being verified:
 * <ol>
 *   <li>{@code softTrimToolResults}, {@code hardClearToolResults}, and
 *       {@code prePruneForSummary} did NOT check {@code PRUNE_EXEMPT_TOOLS}.
 *       A {@code load_skill} or {@code delegateToAgent} result would be
 *       trimmed/cleared/pruned, silently dropping the skill's constraints
 *       or the sub-agent's transcript.</li>
 *   <li>There was no lossless spill-evict path before the LLM summary —
 *       every over-budget conversation paid the LLM-summary token cost
 *       even when spilling to disk would have sufficed.</li>
 * </ol>
 *
 * <p>Each test below asserts the NEW behavior. To confirm they would fail
 * on the old code, revert the Move 4 changes in ConversationWindowManager
 * and re-run — every test in this class should fail.
 */
class ConversationWindowManagerExemptAndSpillTest {

    // Reuse the same constants the production code uses.
    private static final String LOAD_SKILL_BODY =
            "[mate-skill-md]\n# ckjia-shopping\nconstraints:\n- Always confirm before writing\n";
    private static final String DELEGATE_BODY =
            "[sub-agent transcript]\nuser: list files\nassistant: ...";
    private static final String READ_FILE_BODY = "x".repeat(2000);

    private static ConversationWindowManager newManager() {
        // Constructor: (ConversationWindowProperties, MemoryManager, ConversationService)
        // — all can be null for the phases we test (softTrim/hardClear/prePrune
        // don't touch memory or conversation service).
        return new ConversationWindowManager(null, null, null);
    }

    private static ToolResponseMessage trm(String toolName, String body) {
        return ToolResponseMessage.builder()
                .responses(List.of(new ToolResponseMessage.ToolResponse(
                        "call-" + toolName, toolName, body)))
                .build();
    }

    // ==================== Move 4.1: isExemptTool ====================

    @Test
    @DisplayName("isExemptTool(load_skill) → true (NEW: method did not exist pre-Move-4)")
    void loadSkillIsExempt() {
        ToolResponseMessage.ToolResponse r = new ToolResponseMessage.ToolResponse(
                "id", "load_skill", "body");
        assertTrue(ConversationWindowManager.isExemptTool(r),
                "load_skill must be exempt — pre-Move-4 this method did not exist");
    }

    @Test
    @DisplayName("isExemptTool(delegateToAgent) → true")
    void delegateIsExempt() {
        ToolResponseMessage.ToolResponse r = new ToolResponseMessage.ToolResponse(
                "id", "delegateToAgent", "body");
        assertTrue(ConversationWindowManager.isExemptTool(r));
    }

    @Test
    @DisplayName("isExemptTool(delegateParallel) → true")
    void delegateParallelIsExempt() {
        ToolResponseMessage.ToolResponse r = new ToolResponseMessage.ToolResponse(
                "id", "delegateParallel", "body");
        assertTrue(ConversationWindowManager.isExemptTool(r));
    }

    @Test
    @DisplayName("isExemptTool(read_file) → false (non-exempt tool)")
    void readFileIsNotExempt() {
        ToolResponseMessage.ToolResponse r = new ToolResponseMessage.ToolResponse(
                "id", "read_file", "body");
        assertFalse(ConversationWindowManager.isExemptTool(r));
    }

    @Test
    @DisplayName("isExemptTool(null) → false (defensive)")
    void nullIsNotExempt() {
        assertFalse(ConversationWindowManager.isExemptTool(null));
    }

    // ==================== Move 4.2: softTrimToolResults preserves exempt ====================

    @Test
    @DisplayName("softTrimToolResults preserves load_skill body verbatim (would FAIL pre-Move-4)")
    void softTrimPreservesLoadSkillBody() {
        // Pre-Move-4: softTrimToolResults only checked isSpillMarker —
        // load_skill body would be truncated to ~400 chars, destroying
        // the skill constraints. Move 4 adds isExemptTool check.
        ConversationWindowManager mgr = newManager();
        List<Message> messages = new ArrayList<>(List.of(
                trm("load_skill", LOAD_SKILL_BODY),
                trm("read_file", READ_FILE_BODY)));

        int trimmed = mgr.softTrimToolResults(messages);

        // read_file WAS trimmed (non-exempt)
        assertTrue(trimmed >= 1, "non-exempt read_file should be trimmed");
        // load_skill body is UNCHANGED
        ToolResponseMessage loadSkillTrm = (ToolResponseMessage) messages.get(0);
        assertEquals(LOAD_SKILL_BODY, loadSkillTrm.getResponses().get(0).responseData(),
                "load_skill body must survive softTrim verbatim — "
                        + "pre-Move-4 this would have been truncated");
        assertTrue(loadSkillTrm.getResponses().get(0).responseData().contains(
                "Always confirm before writing"),
                "constraint text must survive — pre-Move-4 it was lost");
    }

    @Test
    @DisplayName("softTrimToolResults preserves delegateToAgent body verbatim")
    void softTrimPreservesDelegateBody() {
        ConversationWindowManager mgr = newManager();
        List<Message> messages = new ArrayList<>(List.of(
                trm("delegateToAgent", DELEGATE_BODY)));

        mgr.softTrimToolResults(messages);

        ToolResponseMessage trm = (ToolResponseMessage) messages.get(0);
        assertEquals(DELEGATE_BODY, trm.getResponses().get(0).responseData(),
                "delegateToAgent body must survive softTrim verbatim");
    }

    // ==================== Move 4.3: hardClearToolResults preserves exempt ====================

    @Test
    @DisplayName("hardClearToolResults preserves load_skill body verbatim (would FAIL pre-Move-4)")
    void hardClearPreservesLoadSkillBody() {
        // Pre-Move-4: hardClearToolResults only checked isSpillMarker —
        // load_skill body would be replaced with "[旧工具输出已清理]".
        // This is the most destructive bypass: Phase 2 wipes the entire
        // skill constraints, then Phase 3 LLM summary can't reconstruct
        // them because they're already gone.
        ConversationWindowManager mgr = newManager();
        List<Message> messages = new ArrayList<>(List.of(
                trm("load_skill", LOAD_SKILL_BODY),
                trm("read_file", READ_FILE_BODY)));

        int cleared = mgr.hardClearToolResults(messages);

        // read_file WAS cleared (non-exempt)
        assertTrue(cleared >= 1, "non-exempt read_file should be cleared");
        // load_skill body is UNCHANGED
        ToolResponseMessage loadSkillTrm = (ToolResponseMessage) messages.get(0);
        assertEquals(LOAD_SKILL_BODY, loadSkillTrm.getResponses().get(0).responseData(),
                "load_skill body must survive hardClear verbatim — "
                        + "pre-Move-4 this would have been replaced with a placeholder");
        assertTrue(loadSkillTrm.getResponses().get(0).responseData().contains(
                "Always confirm before writing"),
                "constraint text must survive hardClear");
    }

    @Test
    @DisplayName("hardClearToolResults preserves delegateToAgent body verbatim")
    void hardClearPreservesDelegateBody() {
        ConversationWindowManager mgr = newManager();
        List<Message> messages = new ArrayList<>(List.of(
                trm("delegateToAgent", DELEGATE_BODY)));

        mgr.hardClearToolResults(messages);

        ToolResponseMessage trm = (ToolResponseMessage) messages.get(0);
        assertEquals(DELEGATE_BODY, trm.getResponses().get(0).responseData(),
                "delegateToAgent body must survive hardClear verbatim");
    }

    // ==================== Move 4.4: prePruneForSummary preserves exempt ====================

    @Test
    @DisplayName("prePruneForSummary preserves load_skill body verbatim (would FAIL pre-Move-4)")
    void prePrunePreservesLoadSkillBody() {
        // Pre-Move-4: prePruneForSummary replaced ANY non-spill body >200 chars
        // with "[旧工具输出已清理以节省上下文空间]". load_skill's SKILL.md
        // snapshot is typically >200 chars, so it was ALWAYS pruned here.
        ConversationWindowManager mgr = newManager();
        List<Message> messages = new ArrayList<>(List.of(
                trm("load_skill", LOAD_SKILL_BODY),
                trm("read_file", READ_FILE_BODY)));

        int pruned = mgr.prePruneForSummary(messages);

        // read_file WAS pruned (non-exempt, >200 chars)
        assertTrue(pruned >= 1, "non-exempt read_file should be pruned");
        // load_skill body is UNCHANGED
        ToolResponseMessage loadSkillTrm = (ToolResponseMessage) messages.get(0);
        assertEquals(LOAD_SKILL_BODY, loadSkillTrm.getResponses().get(0).responseData(),
                "load_skill body must survive prePrune verbatim — "
                        + "pre-Move-4 this would have been replaced with a placeholder");
    }

    @Test
    @DisplayName("prePruneForSummary skips ToolResponseMessage entirely when all responses are exempt")
    void prePruneSkipsAllExemptMessage() {
        ConversationWindowManager mgr = newManager();
        List<Message> messages = new ArrayList<>(List.of(
                trm("load_skill", LOAD_SKILL_BODY)));

        int pruned = mgr.prePruneForSummary(messages);

        assertEquals(0, pruned,
                "a ToolResponseMessage with only exempt responses must not be pruned at all");
    }

    // ==================== Move 4.5: spillEvictToolResults (new method) ====================

    @Test
    @DisplayName("spillEvictToolResults returns 0 when toolResultStorage is null (defensive)")
    void spillEvictNoStorage() {
        ConversationWindowManager mgr = newManager();
        List<Message> messages = new ArrayList<>(List.of(
                trm("read_file", READ_FILE_BODY)));
        int spilled = mgr.spillEvictToolResults(messages, "conv-1", "/tmp/ws");
        assertEquals(0, spilled, "null toolResultStorage must no-op");
    }

    @Test
    @DisplayName("spillEvictToolResults returns 0 when conversationId is null")
    void spillEvictNoConversationId() {
        // Even with storage wired, null conversationId must no-op to avoid
        // writing spill files to a meaningless path.
        ConversationWindowManager mgr = newManagerWithStorage(mock(ToolResultStorage.class));
        List<Message> messages = new ArrayList<>(List.of(
                trm("read_file", READ_FILE_BODY)));
        int spilled = mgr.spillEvictToolResults(messages, null, "/tmp/ws");
        assertEquals(0, spilled);
    }

    @Test
    @DisplayName("spillEvictToolResults skips exempt tools (load_skill not spilled)")
    void spillEvictSkipsExempt() {
        // Exempt tools must never be spilled — their content is not
        // safely recoverable (load_skill returns a snapshot that may
        // have been edited since).
        ToolResultStorage storage = mock(ToolResultStorage.class);
        ConversationWindowManager mgr = newManagerWithStorage(storage);
        List<Message> messages = new ArrayList<>(List.of(
                trm("load_skill", LOAD_SKILL_BODY)));

        int spilled = mgr.spillEvictToolResults(messages, "conv-1", "/tmp/ws");

        assertEquals(0, spilled, "load_skill must not be spilled");
    }

    // ==================== Move 4.6: Phase 2.7 integration ====================

    @Test
    @DisplayName("Move 4 invariant: exempt tools survive ALL three phases unmodified")
    void exemptToolsSurviveAllPhases() {
        // This is the integration test: run softTrim → hardClear → prePrune
        // in sequence (same order as compactMessages) and verify the
        // load_skill body is still intact at the end.
        ConversationWindowManager mgr = newManager();
        List<Message> messages = new ArrayList<>(List.of(
                new UserMessage("load the shopping skill"),
                trm("load_skill", LOAD_SKILL_BODY),
                new AssistantMessage("Now let me read a file"),
                trm("read_file", READ_FILE_BODY)));

        mgr.softTrimToolResults(messages);
        mgr.hardClearToolResults(messages);
        mgr.prePruneForSummary(messages);

        ToolResponseMessage loadSkillTrm = (ToolResponseMessage) messages.get(1);
        assertEquals(LOAD_SKILL_BODY, loadSkillTrm.getResponses().get(0).responseData(),
                "load_skill body must survive ALL three phases — "
                        + "this is the core Move 4 fix for 'compression causes attention failure'");

        // read_file WAS modified (cleared to placeholder)
        ToolResponseMessage readFileTrm = (ToolResponseMessage) messages.get(3);
        assertFalse(readFileTrm.getResponses().get(0).responseData().equals(READ_FILE_BODY),
                "non-exempt read_file should have been modified by at least one phase");
    }

    // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段三 C——覆盖预算外 SKILL.md 的 spill、恢复路径与可重载占位符；代码来源：AI生成
    @Test
    @DisplayName("oversized SKILL.md outside pin budget is spilled with a recoverable path")
    void oversizedSkillBodyIsSpilledWhenOutsidePinBudget() {
        String oversized = "[mate-skill-md]\n" + "constraint: keep this verbatim\n".repeat(160);
        String marker = ToolResultStorage.SPILL_MARKER_PREFIX
                + " tool=load_skill full_chars=" + oversized.length()
                + " path=/tmp/skills/call-load_skill.txt\n[Preview]";
        ToolResultStorage storage = mock(ToolResultStorage.class);
        when(storage.persistSkillIfNeeded(oversized, "load_skill", "call-load_skill", "conv-1", "/tmp/ws"))
                .thenReturn(marker);
        ConversationWindowManager mgr = newManagerWithPin(0, 1, storage);
        List<Message> messages = new ArrayList<>(List.of(trm("load_skill", oversized)));

        int spilled = mgr.spillEvictToolResults(messages, "conv-1", "/tmp/ws");

        assertEquals(1, spilled);
        String body = ((ToolResponseMessage) messages.get(0)).getResponses().get(0).responseData();
        assertEquals(marker, body);
        verify(storage).persistSkillIfNeeded(oversized, "load_skill", "call-load_skill", "conv-1", "/tmp/ws");
    }

    @Test
    @DisplayName("unpinned SKILL.md is replaced by a re-loadable placeholder")
    void unpinnedSkillBodyGetsReloadablePlaceholder() {
        ConversationWindowManager mgr = newManagerWithPin(0, 1, null);
        String body = "SKILL.md\n" + "rule: do not skip\n".repeat(30);
        List<Message> messages = new ArrayList<>(List.of(trm("load_skill", body)));

        mgr.prePruneForSummary(messages);

        String cleared = ((ToolResponseMessage) messages.get(0)).getResponses().get(0).responseData();
        assertTrue(cleared.contains("call load_skill again"),
                "unpinned skill body must tell the model how to recover it; was: " + cleared);
    }

    @Test
    @DisplayName("aged spilled skill placeholder keeps the on-disk path")
    void agedSpilledSkillKeepsPath() {
        String spillMarker = ToolResultStorage.SPILL_MARKER_PREFIX
                + " tool=load_skill full_chars=9000 path=/tmp/skills/call-1.txt\n[Preview]";

        String placeholder = ConversationWindowManager.buildEvictedSkillPlaceholder(spillMarker);

        assertTrue(placeholder.contains("/tmp/skills/call-1.txt"));
        assertTrue(placeholder.contains("load_skill"));
    }

    // 修改人:祝奔；时间：2026-12-03T09:59:56.890Z；修改原因/内容：补充 context_usage 前后对比测试，验证工具响应正文裁剪后历史 token 与占用量真实下降；代码来源：AI生成
    @Test
    @DisplayName("fitToWindow broadcasts a lower historyTokens after tool response compaction")
    @SuppressWarnings("unchecked")
    void contextUsageDropsAfterCompaction() {
        ConversationWindowProperties props = new ConversationWindowProperties();
        props.setDefaultMaxInputTokens(3000);
        props.setCompactTriggerRatio(0.5);
        props.setPreserveRecentPairs(2);
        props.setProtectLastMinMessages(4);
        props.setPairSafeMinPrefixToCompact(2);

        ConversationWindowManager mgr = new ConversationWindowManager(props, null, null);
        ChatStreamTracker tracker = mock(ChatStreamTracker.class);
        mgr.setStreamTracker(tracker);

        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of(
                new Generation(new AssistantMessage("SUMMARY")))));

        // 修改人:祝奔；时间：2026-12-03T10:09:03.958Z；修改原因/内容：测试正文改为互不相同，避免被预裁剪去重导致压缩不触发；代码来源：AI生成
        List<Message> history = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            history.add(new UserMessage("turn-" + i));
            history.add(trm("read_file", "x".repeat(2000) + i));
        }

        mgr.fitToWindow(history, "system", "current", 3000, chatModel, "conv-usage", null);

        ArgumentCaptor<Object> payloadCaptor = ArgumentCaptor.forClass(Object.class);
        verify(tracker, times(2)).broadcastObject(eq("conv-usage"), eq("context_usage"), payloadCaptor.capture());

        Map<String, Object> before = (Map<String, Object>) payloadCaptor.getAllValues().get(0);
        Map<String, Object> after = (Map<String, Object>) payloadCaptor.getAllValues().get(1);
        int beforeHistory = ((Number) before.get("historyTokens")).intValue();
        int afterHistory = ((Number) after.get("historyTokens")).intValue();
        int beforeUsed = ((Number) before.get("usedTokens")).intValue();
        int afterUsed = ((Number) after.get("usedTokens")).intValue();

        assertTrue(beforeHistory > afterHistory,
                "historyTokens must fall after tool response trimming: " + beforeHistory + " -> " + afterHistory);
        assertTrue(beforeUsed > afterUsed,
                "usedTokens must fall after compaction: " + beforeUsed + " -> " + afterUsed);
    }

    // 修改人:祝奔；时间：2026-12-03T10:17:37.647Z；修改原因/内容：补充历史预算与压缩后钳制测试，覆盖固定前缀过大导致 usedTokens 超窗口的问题；代码来源：AI生成
    @Test
    @DisplayName("historyBudget never exceeds the window left by fixed prefix")
    void historyBudgetRespectsRemainingWindow() {
        ConversationWindowManager mgr = newManager();

        assertEquals(0, mgr.computeHistoryBudget(32000, 40000, 1600),
                "fixed prefix already exceeds the window — history budget must be zero");
        assertEquals(10400, mgr.computeHistoryBudget(32000, 20000, 1600),
                "history budget must subtract system/current/tools and the safety reserve");
    }

    @Test
    @DisplayName("post-compaction clamp forces an oversized tool response under budget")
    void postCompactionClampForcesBudget() {
        ConversationWindowManager mgr = newManager();
        List<Message> history = List.of(trm("read_file", "x".repeat(10000)));

        List<Message> clamped = mgr.enforcePostCompactionBudget(history, 500, "conv-clamp", null);

        assertTrue(TokenEstimator.estimatePromptTokens(clamped) <= 500,
                "clamped history must fit the budget: " + TokenEstimator.estimatePromptTokens(clamped));
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：补充窗口预算优化回归测试（内容缓存键、摘要保护、零预算跳过 LLM、目标占比与自适应余量）；代码来源：AI生成
    @Test
    @DisplayName("summary cache key is scoped by content fingerprint and compression round")
    void summaryCacheKeyIsContentAndRoundScoped() {
        List<Message> a = List.of(new UserMessage("goal-A"), new UserMessage("tail-A"));
        List<Message> b = List.of(new UserMessage("goal-B"), new UserMessage("tail-B"));

        String keyA0 = ConversationWindowManager.summaryCacheKey("conv", a, 0);
        String keyB0 = ConversationWindowManager.summaryCacheKey("conv", b, 0);
        String keyA1 = ConversationWindowManager.summaryCacheKey("conv", a, 1);

        assertFalse(keyA0.equals(keyB0), "same message count with different content must not share a cache key");
        assertFalse(keyA0.equals(keyA1), "a new compression round must not reuse the previous summary");
    }

    @Test
    @DisplayName("post-compaction clamp keeps the generated summary artifact")
    void postCompactionClampKeepsSummaryArtifact() {
        ConversationWindowProperties props = new ConversationWindowProperties();
        ConversationWindowManager mgr = new ConversationWindowManager(props, null, null);
        List<Message> history = List.of(
                new UserMessage(ConversationWindowManager.SUMMARY_PREFIX + "kept summary"),
                trm("read_file", "y".repeat(10000)));

        List<Message> clamped = mgr.enforcePostCompactionBudget(history, 120, "conv-clamp-summary", null);

        assertTrue(clamped.stream().anyMatch(m -> m.getText() != null
                        && m.getText().startsWith(ConversationWindowManager.SUMMARY_PREFIX)),
                "the summary must survive deterministic clamping");
        assertTrue(TokenEstimator.estimatePromptTokens(clamped) <= 120);
    }

    @Test
    @DisplayName("zero history budget drops history without calling the summary LLM")
    void zeroBudgetSkipsSummaryLlm() {
        ConversationWindowManager mgr = new ConversationWindowManager(
                new ConversationWindowProperties(), null, null);
        ChatModel chatModel = mock(ChatModel.class);

        List<Message> result = mgr.fitToWindow(
                List.of(new UserMessage("old history")), "s".repeat(1000), "current",
                100, chatModel, "conv-zero-budget", null);

        assertTrue(result.isEmpty(), "fixed prefix larger than the window leaves no room for history");
        verify(chatModel, times(0)).call(any(Prompt.class));
    }

    @Test
    @DisplayName("post-compaction target and safety reserve are window calibrated")
    void budgetHelpersAreWindowCalibrated() {
        ConversationWindowManager mgr = new ConversationWindowManager(
                new ConversationWindowProperties(), null, null);

        // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：默认压缩后目标占比降到 0.70，同步更新断言；代码来源：AI生成
        assertEquals(700, mgr.postCompactionTargetWindow(1000));
        assertEquals(256, mgr.computeSafetyReserve(1000));
        assertEquals(6400, mgr.computeSafetyReserve(200000));
    }

    // 修改人:祝奔；时间：2026-12-04T03:41:50.444Z；修改原因/内容：补充窗口预算回归测试（目标占比生效、缓存键中间差异、首轮超长诊断、钳制优先收缩摘要）；代码来源：AI生成
    @Test
    @DisplayName("post-compaction target only takes effect below the trigger ratio")
    void effectiveTargetFallsBackWhenAtOrAboveTrigger() {
        ConversationWindowProperties props = new ConversationWindowProperties();
        ConversationWindowManager mgr = new ConversationWindowManager(props, null, null);

        assertEquals(700, mgr.effectivePostCompactionTargetWindow(1000, 750));
        props.setPostCompactionTargetRatio(0.90);
        assertEquals(750, mgr.effectivePostCompactionTargetWindow(1000, 750));
    }

    @Test
    @DisplayName("summary cache key distinguishes middle content changes")
    void summaryCacheKeyIncludesMiddleContent() {
        List<Message> a = List.of(new UserMessage("goal"), new UserMessage("middle-A"), new UserMessage("tail"));
        List<Message> b = List.of(new UserMessage("goal"), new UserMessage("middle-B"), new UserMessage("tail"));

        assertFalse(ConversationWindowManager.summaryCacheKey("conv", a, 0)
                .equals(ConversationWindowManager.summaryCacheKey("conv", b, 0)));
    }

    @Test
    @DisplayName("first-turn fixed prefix overflow emits a diagnostic event")
    void firstTurnOverflowEmitsDiagnostic() {
        ConversationWindowManager mgr = new ConversationWindowManager(
                new ConversationWindowProperties(), null, null);
        ChatStreamTracker tracker = mock(ChatStreamTracker.class);
        mgr.setStreamTracker(tracker);
        ChatModel chatModel = mock(ChatModel.class);

        List<Message> result = mgr.fitToWindow(
                List.of(), "s".repeat(4000), "current", 100, chatModel, "conv-first", null);

        assertTrue(result.isEmpty());
        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(tracker).broadcastObject(eq("conv-first"), eq("compact_status"), payload.capture());
        @SuppressWarnings("unchecked")
        Map<String, Object> event = (Map<String, Object>) payload.getValue();
        assertEquals("skipped", event.get("status"));
        assertEquals("first_turn_overflow", event.get("reason"));
    }

    @Test
    @DisplayName("final clamp shrinks the summary before dropping the recent tail")
    void clampShrinksSummaryBeforeDroppingTail() {
        ConversationWindowManager mgr = new ConversationWindowManager(
                new ConversationWindowProperties(), null, null);
        List<Message> history = List.of(
                new UserMessage(ConversationWindowManager.SUMMARY_PREFIX + "x".repeat(3000)),
                new UserMessage("recent-tail"));

        List<Message> clamped = mgr.enforcePostCompactionBudget(history, 400, "conv-clamp-priority", null);

        assertTrue(clamped.stream().anyMatch(m -> m.getText() != null
                && m.getText().startsWith(ConversationWindowManager.SUMMARY_PREFIX)),
                "summary must survive as a shortened artifact");
        assertTrue(clamped.stream().anyMatch(m -> "recent-tail".equals(m.getText())),
                "recent tail must not be dropped while the summary can still shrink");
    }

    // ==================== helpers ====================

    // 修改人:祝奔；时间：2026-12-03T07:54:35.500Z；修改原因/内容：阶段三 C——测试skill pin预算与spill回退；代码来源：AI生成
    private static ConversationWindowManager newManagerWithStorage(ToolResultStorage storage) {
        ConversationWindowManager mgr = new ConversationWindowManager(null, null, null);
        mgr.setToolResultStorage(storage);
        return mgr;
    }

    private static ConversationWindowManager newManagerWithPin(int maxCount, int maxChars,
                                                              ToolResultStorage storage) {
        ConversationWindowProperties props = new ConversationWindowProperties();
        props.setSkillPinMaxCount(maxCount);
        props.setSkillPinMaxChars(maxChars);
        ConversationWindowManager mgr = new ConversationWindowManager(props, null, null);
        mgr.setToolResultStorage(storage);
        return mgr;
    }
}
