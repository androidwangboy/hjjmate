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

    // 修改人:祝奔；时间：2026-12-29T08:35:30.000Z；修改原因/内容：父块只存标题，更新标题分组单测断言父块为标题、子块为 20/6 条条件；代码来源：AI生成
    @Test
    void headingGroupsTitleWithItsConditionList() {
        String text = "活动无耐力\n\n"
                + "心率异常\n心肌缺血\n心律失常\n心肌梗塞\n骨髓抑制Ⅲ度\n骨髓抑制Ⅳ度\n呼吸困难\n疲乏\n"
                + "全身无力\n虚弱\n发热\n乏力\n头晕\n血氧饱和度<90%\n氧气吸入>5L/min\n劳力性呼吸困难\n"
                + "跌倒评估单：高危\n自理评估单：高度\n压疮评估：高危、极高危\n疼痛评估>6分\n\n"
                + "疲惫\n\n"
                + "肾功能血钾＜3.5\n血红蛋白低于正常值\n慢性疲劳综合征\n乏力\nBMI指数\n疼痛评分\n ";

        List<WikiSeparatorChunker.HeadingGroup> groups = WikiSeparatorChunker.splitByHeadingGroup(
                text, 0, text.length(), "\n\n", 100);

        assertThat(groups).hasSize(2);
        // 父块只存标题行本身
        assertThat(text.substring(groups.get(0).titleStart(), groups.get(0).titleEnd())).isEqualTo("活动无耐力");
        assertThat(text.substring(groups.get(1).titleStart(), groups.get(1).titleEnd())).isEqualTo("疲惫");

        List<int[]> firstChildren = WikiSeparatorChunker.splitBySeparator(
                text, groups.get(0).contentStart(), groups.get(0).contentEnd(), "\n", 600, 80, false);
        List<int[]> secondChildren = WikiSeparatorChunker.splitBySeparator(
                text, groups.get(1).contentStart(), groups.get(1).contentEnd(), "\n", 600, 80, false);
        assertThat(firstChildren).hasSize(20);
        assertThat(secondChildren).hasSize(6);
        assertThat(text.substring(firstChildren.get(0)[0], firstChildren.get(0)[1]).trim()).isEqualTo("心率异常");
        assertThat(text.substring(secondChildren.get(0)[0], secondChildren.get(0)[1]).trim()).isEqualTo("肾功能血钾＜3.5");
    }

    @Test
    void headingGroupKeepsPreambleWithoutTitle() {
        // 首段为多行正文（非单行短标题），应独立成无标题组，其后标题正常分组
        String text = "前言第一行\n前言第二行\n\n标题一\n\n条目A\n条目B\n";
        List<WikiSeparatorChunker.HeadingGroup> groups = WikiSeparatorChunker.splitByHeadingGroup(
                text, 0, text.length(), "\n\n", 100);
        assertThat(groups).hasSize(2);
        // 无标题组：父块取首段文本，正文区间覆盖整组
        assertThat(text.substring(groups.get(0).titleStart(), groups.get(0).titleEnd())).isEqualTo("前言第一行\n前言第二行");
        assertThat(groups.get(0).contentStart()).isEqualTo(groups.get(0).titleStart());
        assertThat(text.substring(groups.get(1).titleStart(), groups.get(1).titleEnd())).isEqualTo("标题一");
        assertThat(text.substring(groups.get(1).contentStart(), groups.get(1).contentEnd())).startsWith("条目A\n条目B");
    }

    // 修改人:祝奔；时间：2026-12-29T08:54:14.000Z；修改原因/内容：验证落库文本去尾部分隔符与空白；代码来源：AI生成
    @Test
    void trimTrailingRemovesSeparatorAndWhitespace() {
        String text = "心率异常\n疼痛评分\n ";
        assertThat(text.substring(0, WikiSeparatorChunker.trimTrailing(text, 0, 5, "\n"))).isEqualTo("心率异常");
        assertThat(text.substring(5, WikiSeparatorChunker.trimTrailing(text, 5, text.length(), "\n"))).isEqualTo("疼痛评分");

        String para = "活动无耐力\n\n";
        assertThat(para.substring(0, WikiSeparatorChunker.trimTrailing(para, 0, para.length(), "\n\n")))
                .isEqualTo("活动无耐力");
    }
}
