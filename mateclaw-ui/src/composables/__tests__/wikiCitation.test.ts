// 修改人:祝奔；时间：2026-12-16T07:32:41.134Z；修改原因/内容：新增来源引用渲染回归测试，覆盖来源表出现在正文中间时其后正文的 [n] 仍为链接；代码来源：AI生成
import { describe, expect, it } from 'vitest'
import { useMarkdownRenderer } from '../useMarkdownRenderer'

const { renderMarkdown } = useMarkdownRenderer()

function citationIndexes(html: string): string[] {
  return Array.from(html.matchAll(/data-citation-index="(\d+)"/g), (m) => m[1])
}

describe('wiki citation rendering', () => {
  it('links [n] in body text that follows a mid-answer source table', () => {
    const md = [
      '通用定位链路 [1]。不同环境需区分场景 [2][3][4]。',
      '',
      '来源：',
      '[5] 临时医嘱执行同步',
      '',
      '## 第二步',
      '',
      '场景 A 走消息推送 [2]，场景 C 走定时拉取 [4]，扫码场景 [5]。',
      '',
      '**参考来源**',
      '[1] 接口平台运维排查',
      '[2] Kettle数据同步',
      '[3] 临时医嘱执行同步',
      '[4] 移动护理扫码执行单',
      '[5] 移动护理扫码执行单',
    ].join('\n')

    const html = renderMarkdown(md)
    const linked = citationIndexes(html)

    // Body markers on BOTH sides of the mid-answer table must be linked.
    expect(linked).toContain('1')
    expect(linked).toContain('4')
    // The [4] after the mid-answer table used to be left as plain text.
    expect((html.match(/data-citation-index="4"/g) || []).length).toBeGreaterThanOrEqual(2)
  })

  it('leaves [n] untouched when no source table exists', () => {
    const html = renderMarkdown('这只是正文里的 [1] 和 [4]，没有来源表。')
    expect(html).not.toContain('wiki-citation')
    expect(html).toContain('[1]')
  })

  it('builds titles from source rows wherever the table sits', () => {
    const md = [
      '来源：',
      '[4] 移动护理扫码执行单 - 排障',
      '',
      '正文引用 [4]。',
    ].join('\n')
    const html = renderMarkdown(md)
    expect(html).toContain('data-citation-title="移动护理扫码执行单"')
  })
})
