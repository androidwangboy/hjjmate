package vip.mate.agent.context;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.Collection;
import java.util.List;

/**
 * Token 估算工具类
 * <p>
 * 按字符类型分段估算：
 * <ul>
 *   <li>CJK 字符（中日韩）：约 1 字符 ≈ 1 token</li>
 *   <li>ASCII 字符（英文、数字、符号）：约 4 字符 ≈ 1 token</li>
 * </ul>
 * 这是保守估算（偏高），确保压缩阈值不会触发过晚。
 *
 * @author MateClaw Team
 */
public final class TokenEstimator {

    /** 每条消息的固定开销 token（role 标记、分隔符等） */
    static final int PER_MESSAGE_OVERHEAD = 4;

    /**
     * Per-tool wrapper overhead: function/type:object boilerplate, name and
     * description framing, parameters key, and JSON braces around the schema.
     * Conservative — slightly overestimates so budget guards don't underrun.
     */
    static final int PER_TOOL_OVERHEAD = 12;

    // 修改人:祝奔；时间：2026-12-03T09:59:56.890Z；修改原因/内容：新增 provider 可见估算的结构开销常量，避免工具响应正文与工具调用参数被 getText() 漏算；代码来源：AI生成
    /** Tool response framing (id/name/role) not covered by responseData(). */
    static final int PER_TOOL_RESPONSE_OVERHEAD = 6;
    /** Tool call framing (id/type/name) not covered by arguments(). */
    static final int PER_TOOL_CALL_OVERHEAD = 6;

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：修复当前轮消息预算漏算图片等媒体附件导致 historyBudget 偏大的问题；代码来源：AI生成
    /** Conservative per-media token charge; media payloads are not part of getText(). */
    static final int PER_MEDIA_TOKEN_ESTIMATE = 1024;

    private TokenEstimator() {
    }

    /**
     * 估算文本 token 数。
     * CJK 字符按 1:1，ASCII 按 4:1，其他 Unicode 按 1.5:1。
     */
    public static int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int cjkChars = 0;
        int asciiChars = 0;
        int otherChars = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (isCJK(c)) {
                cjkChars++;
            } else if (c <= 0x7F) {
                asciiChars++;
            } else {
                otherChars++;
            }
        }
        // CJK: 1 char ≈ 1 token; ASCII: 4 chars ≈ 1 token; Other: 1.5 chars ≈ 1 token
        return cjkChars + (asciiChars + 3) / 4 + (otherChars * 2 + 2) / 3;
    }

    /**
     * 估算单条消息 token 数（内容 + 消息开销）
     */
    public static int estimateTokens(Message message) {
        if (message == null) {
            return 0;
        }
        return estimateTokens(message.getText()) + PER_MESSAGE_OVERHEAD;
    }

    /**
     * 估算消息列表总 token 数
     */
    public static int estimateTokens(List<Message> messages) {
        if (messages == null || messages.isEmpty()) {
            return 0;
        }
        return messages.stream()
                .mapToInt(TokenEstimator::estimateTokens)
                .sum();
    }

    /**
     * Estimate the token cost actually visible to the provider for one message.
     * Unlike {@link #estimateTokens(Message)} this includes tool response bodies
     * and tool-call arguments, which Spring AI stores outside {@code getText()}.
     */
    // 修改人:祝奔；时间：2026-12-03T09:59:56.890Z；修改原因/内容：新增 provider 可见消息 token 估算，覆盖 ToolResponseMessage.responseData 与 AssistantMessage.toolCalls.arguments；代码来源：AI生成
    public static int estimatePromptTokens(Message message) {
        if (message == null) {
            return 0;
        }

        int tokens = estimateTokens(message.getText());
        if (message instanceof ToolResponseMessage toolResponse) {
            if (toolResponse.getResponses() != null) {
                for (ToolResponseMessage.ToolResponse response : toolResponse.getResponses()) {
                    if (response == null) {
                        continue;
                    }
                    tokens += estimateTokens(response.name())
                            + estimateTokens(response.responseData())
                            + PER_TOOL_RESPONSE_OVERHEAD;
                }
            }
        } else if (message instanceof AssistantMessage assistant) {
            if (assistant.getToolCalls() != null) {
                for (AssistantMessage.ToolCall call : assistant.getToolCalls()) {
                    if (call == null) {
                        continue;
                    }
                    tokens += estimateTokens(call.type())
                            + estimateTokens(call.name())
                            + estimateTokens(call.arguments())
                            + PER_TOOL_CALL_OVERHEAD;
                }
            }
        }
        return tokens + PER_MESSAGE_OVERHEAD;
    }

    /**
     * Estimate the provider-visible token cost of a message list.
     * Kept separate from {@link #estimateTokens(List)} so text-only callers
     * keep their previous accounting while prompt-budget callers see tool bodies.
     */
    public static int estimatePromptTokens(List<Message> messages) {
        if (messages == null || messages.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (Message message : messages) {
            total += estimatePromptTokens(message);
        }
        return total;
    }

    // 修改人:祝奔；时间：2026-12-04T02:37:41.716Z；修改原因/内容：新增当前轮用户消息的媒体 token 估算，供窗口预算把真实附件体积计入固定前缀；代码来源：AI生成
    /**
     * Extra provider-visible cost of media attached to the current user turn.
     * Text is already covered by {@link #estimatePromptTokens(Message)};
     * images are charged a flat conservative amount because their real token
     * cost depends on the model's image encoder and is unknown here.
     */
    public static int estimateMediaTokens(UserMessage message) {
        if (message == null || message.getMedia() == null || message.getMedia().isEmpty()) {
            return 0;
        }
        return message.getMedia().size() * PER_MEDIA_TOKEN_ESTIMATE;
    }

    /**
     * Estimate the token cost of the tool definitions sent on every LLM call
     * (name + description + JSON inputSchema, plus per-tool wrapper overhead).
     * <p>
     * A heavily-bound agent (multiple MCP servers, many built-ins) can carry
     * several thousand tokens of tool schema on every request — leaving them
     * out of the context-window budget makes compression decisions fire too
     * late and on small models triggers HTTP 400 once the request actually
     * goes out.
     */
    public static int estimateToolsTokens(Collection<ToolCallback> callbacks) {
        if (callbacks == null || callbacks.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (ToolCallback cb : callbacks) {
            if (cb == null) continue;
            ToolDefinition def;
            try {
                def = cb.getToolDefinition();
            } catch (Exception e) {
                continue;
            }
            if (def == null) continue;
            total += estimateTokens(def.name())
                    + estimateTokens(def.description())
                    + estimateTokens(def.inputSchema())
                    + PER_TOOL_OVERHEAD;
        }
        return total;
    }

    /**
     * 判断是否为 CJK 字符（中日韩统一表意文字 + 常用标点）
     */
    private static boolean isCJK(char c) {
        Character.UnicodeBlock block = Character.UnicodeBlock.of(c);
        return block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                || block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A
                || block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_B
                || block == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS
                || block == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
                || block == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS
                || block == Character.UnicodeBlock.HIRAGANA
                || block == Character.UnicodeBlock.KATAKANA
                || block == Character.UnicodeBlock.HANGUL_SYLLABLES
                || block == Character.UnicodeBlock.BOPOMOFO;
    }
}
