package vip.mate.wiki.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * WikiSeparatorChunker 单元测试：验证父/子分隔符切分、分段合并与大小上限保护。
 */
// 修改人:祝奔；时间：2026-12-28T10:57:45.704Z；修改原因/内容：新增分隔符切分器单元测试；代码来源：AI生成
class WikiSeparatorChunkerTest {

    @Test
    void mergeAdjacentParagraphsUpToMaxSize() {
        // 5 个段落，每段 100 字 + 2 字分隔符 = 102 字符，maxSize 设为 250 可合并 2 段
        String para = "a".repeat(100);
        String text = String.join("\n\n", para, para, para, para, para);
        List<int[]> ranges = WikiSeparatorChunker.splitBySeparator(
                text, 0, text.length(), "\n\n", 250, 0, true);

        // 100+2+100=202 <=250，三段拼接 304>250 → 分成 [2段, 2段, 1段] 共 3 块
        assertThat(ranges).hasSize(3);
        assertThat(ranges.get(0)[0]).isEqualTo(0);
        // 原子段保留段尾分隔符以保证原文偏移连续：块内容 = 段1\n\n + 段2\n\n
        assertThat(text.substring(ranges.get(0)[0], ranges.get(0)[1])).isEqualTo(para + "\n\n" + para + "\n\n");
        assertThat(ranges.get(ranges.size() - 1)[1]).isEqualTo(text.length());
    }

    @Test
    void strictSeparatorModeProducesOneChunkPerParagraph() {
        String text = "第一段内容\n\n第二段内容\n\n第三段内容";
        List<int[]> ranges = WikiSeparatorChunker.splitBySeparator(
                text, 0, text.length(), "\n\n", 500, 80, false);

        assertThat(ranges).hasSize(3);
        assertThat(text.substring(ranges.get(0)[0], ranges.get(0)[1])).isEqualTo("第一段内容\n\n");
        assertThat(text.substring(ranges.get(1)[0], ranges.get(1)[1])).isEqualTo("第二段内容\n\n");
        assertThat(text.substring(ranges.get(2)[0], ranges.get(2)[1])).isEqualTo("第三段内容");
    }

    @Test
    void overlongSingleParagraphFallsBackToSizeSplitting() {
        // 单段 1000 字无分隔符，maxSize=300 → 二次大小切分
        String text = "字".repeat(1000);
        List<int[]> ranges = WikiSeparatorChunker.splitBySeparator(
                text, 0, text.length(), "\n\n", 300, 0, false);
        assertThat(ranges.size()).isGreaterThanOrEqualTo(4);
        for (int[] r : ranges) {
            assertThat(r[1] - r[0]).isLessThanOrEqualTo(300);
        }
    }

    @Test
    void childChunkingByNewlineInsideParentRange() {
        // 父区间 [10, len-10)，按 \n 切子块，验证偏移在父区间之内
        String head = "x".repeat(10);
        String tail = "y".repeat(10);
        String body = "第一行\n第二行\n第三行";
        String text = head + body + tail;
        List<int[]> ranges = WikiSeparatorChunker.splitBySeparator(
                text, 10, 10 + body.length(), "\n", 100, 0, false);

        assertThat(ranges).hasSize(3);
        for (int[] r : ranges) {
            assertThat(r[0]).isGreaterThanOrEqualTo(10);
            assertThat(r[1]).isLessThanOrEqualTo(10 + body.length());
        }
        assertThat(text.substring(ranges.get(1)[0], ranges.get(1)[1])).isEqualTo("第二行\n");
    }

    @Test
    void blankOrMissingSeparatorFallsBackToSizeSplit() {
        String text = "abcde".repeat(100); // 500 chars, no newline
        List<int[]> emptySep = WikiSeparatorChunker.splitBySeparator(
                text, 0, text.length(), "", 150, 0, true);
        assertThat(emptySep).hasSize(4);

        List<int[]> missingSep = WikiSeparatorChunker.splitBySeparator(
                text, 0, text.length(), "\n\n", 150, 0, true);
        assertThat(missingSep).hasSize(4);
    }
}
