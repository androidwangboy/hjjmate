package vip.mate.wiki.service;

import java.util.ArrayList;
import java.util.List;

/**
 * 父子分段的「分隔符优先 + 大小上限保护」切分器（参照 dify Segmentation 的 separator 语义）。
 * <p>
 * 行为说明：
 * <ul>
 *   <li>先按 {@code separator}（如父块 {@code \n\n}、子块 {@code \n}）把区间切成原子分段，
 *       偏移严格基于原文计算，保留分隔符原文不丢失。</li>
 *   <li>{@code mergeSegments = true}：相邻原子分段贪心合并到不超过 {@code maxSize} 字符后成块；
 *       单个原子分段本身超过 {@code maxSize} 时，按句子边界 + 重叠做二次大小切分。</li>
 *   <li>{@code mergeSegments = false}：严格按分隔符切，一个分段一块（超过 {@code maxSize} 的单段
 *       仍按大小二次切分，避免超出模型/向量的容量上限）。</li>
 *   <li>{@code separator} 为空或区间内未出现分隔符：回退为按 {@code maxSize} 大小切分，
 *       与原有 {@code splitRangeWithSize} 行为等价。</li>
 * </ul>
 * 返回值为 [startOffset, endOffset) 的绝对偏移区间列表，内容通过 text.substring(start, end) 取得。
 *
 * @author MateClaw Team
 */
// 修改人:祝奔；时间：2026-12-28T10:57:45.704Z；修改原因/内容：新增按分隔符切分工具类，支持父子分段标识符与多个子节点切分；代码来源：AI生成
public final class WikiSeparatorChunker {

    private WikiSeparatorChunker() {
    }

    public static List<int[]> splitBySeparator(String text, int rangeStart, int rangeEnd,
                                               String separator, int maxSize, int overlap,
                                               boolean mergeSegments) {
        int size = Math.max(100, maxSize);
        int safeOverlap = Math.max(0, Math.min(overlap, size / 2));
        int startBound = Math.max(0, Math.min(rangeStart, text.length()));
        int endBound = Math.max(startBound, Math.min(rangeEnd, text.length()));
        if (startBound >= endBound) return List.of();

        String sep = separator == null ? "" : separator;
        if (sep.isEmpty()) {
            return splitBySize(text, startBound, endBound, size, safeOverlap);
        }

        // 1. 切原子分段（保留分隔符在段尾，保证原文拼接还原一致）
        List<int[]> atoms = new ArrayList<>();
        int pos = startBound;
        while (pos < endBound) {
            int idx = text.indexOf(sep, pos);
            if (idx < 0 || idx >= endBound) {
                atoms.add(new int[]{pos, endBound});
                break;
            }
            int atomEnd = Math.min(idx + sep.length(), endBound);
            if (atomEnd > pos) {
                atoms.add(new int[]{pos, atomEnd});
            }
            pos = atomEnd;
            if (atoms.size() > 1_000_000) break; // 防御极端输入
        }
        if (atoms.isEmpty()) return List.of();

        // 区间完全不含分隔符（只有 1 个原子段）→ 直接大小切，走快速路径
        if (atoms.size() == 1) {
            return splitBySize(text, atoms.get(0)[0], atoms.get(0)[1], size, safeOverlap);
        }

        List<int[]> result = new ArrayList<>();
        if (!mergeSegments) {
            // 严格按分隔符切：每个非空白分段一个块，超长段二次大小切
            for (int[] atom : atoms) {
                if (isBlank(text, atom[0], atom[1])) continue;
                if (atom[1] - atom[0] <= size) {
                    result.add(atom);
                } else {
                    result.addAll(splitBySize(text, atom[0], atom[1], size, safeOverlap));
                }
            }
            return result;
        }

        // 贪心合并相邻原子分段，块长不超过 size
        int curStart = -1, curEnd = -1;
        for (int[] atom : atoms) {
            if (isBlank(text, atom[0], atom[1])) continue; // 忽略纯空白段
            int atomLen = atom[1] - atom[0];
            if (atomLen > size) {
                if (curStart >= 0) {
                    result.add(new int[]{curStart, curEnd});
                    curStart = -1;
                }
                result.addAll(splitBySize(text, atom[0], atom[1], size, safeOverlap));
            } else if (curStart < 0) {
                curStart = atom[0];
                curEnd = atom[1];
            } else if (atom[1] - curStart <= size) {
                curEnd = atom[1];
            } else {
                result.add(new int[]{curStart, curEnd});
                curStart = atom[0];
                curEnd = atom[1];
            }
        }
        if (curStart >= 0) {
            result.add(new int[]{curStart, curEnd});
        }
        return result;
    }

    /** 按字符大小 + 句子边界优先切分指定区间（overlap 防边界语义丢失）。 */
    private static List<int[]> splitBySize(String text, int startBound, int endBound, int size, int overlap) {
        List<int[]> out = new ArrayList<>();
        int start = startBound;
        while (start < endBound) {
            int end = Math.min(start + size, endBound);
            if (end < endBound) {
                int breakAt = findBoundary(text, start, end, size);
                if (breakAt > start && breakAt <= end) end = breakAt;
            }
            out.add(new int[]{start, end});
            int nextStart = end - overlap;
            if (nextStart <= start) nextStart = end;
            start = nextStart;
        }
        return out;
    }

    /** 句子边界优先级与 WikiProcessingService 保持一致：段落 > 中文句号 > 英文句号 > 换行 > 空格。 */
    private static int findBoundary(String text, int start, int end, int size) {
        int half = start + size / 2;
        int lastPara = text.lastIndexOf("\n\n", end);
        if (lastPara > half && lastPara + 2 <= end) return lastPara + 2;
        int lastCn = text.lastIndexOf("。", end);
        if (lastCn > half && lastCn + 1 <= end) return lastCn + 1;
        for (int i = end - 1; i > half; i--) {
            if (text.charAt(i) == '.' && i + 1 < text.length()
                    && (text.charAt(i + 1) == ' ' || text.charAt(i + 1) == '\n')
                    && i > 0 && Character.isLowerCase(text.charAt(i - 1))) {
                return i + 1;
            }
        }
        int lastNl = text.lastIndexOf("\n", end);
        if (lastNl > half && lastNl + 1 <= end) return lastNl + 1;
        int lastSp = text.lastIndexOf(" ", end);
        if (lastSp > half && lastSp + 1 <= end) return lastSp + 1;
        return end;
    }

    private static boolean isBlank(String text, int s, int e) {
        for (int i = s; i < e; i++) {
            if (!Character.isWhitespace(text.charAt(i))) return false;
        }
        return true;
    }
}
