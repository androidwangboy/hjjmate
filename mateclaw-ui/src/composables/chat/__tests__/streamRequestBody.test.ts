import { describe, expect, it } from 'vitest'
import { buildChatStreamRequestBody, authoritativeMessageUpdate, draftContentSegmentIndexes } from '../useChat'

describe('buildChatStreamRequestBody', () => {
  it('serializes agentId as a string before JSON.stringify touches the request body', () => {
    const body = buildChatStreamRequestBody('', {
      conversationId: 'wecom:2079870010935783426:DeBaDe',
      agentId: '2079862124134313986',
      contentParts: [],
    })

    expect(body.agentId).toBe('2079862124134313986')
    expect(JSON.stringify(body)).toContain('"agentId":"2079862124134313986"')
  })

  it('preserves the exact approval id when several approvals coexist', () => {
    const body = buildChatStreamRequestBody('/deny', {
      conversationId: 'conv-multi-approval',
      agentId: '1000000001',
      contentParts: [],
      pendingApprovalId: 'pending-newest',
    })

    expect(body.pendingApprovalId).toBe('pending-newest')
  })
})

// 修改人:祝奔；时间：2026-12-16T06:52:13.272Z；修改原因/内容：覆盖权威全文替换：就地规范化来源行后只保留一份规范文本；代码来源：AI生成
describe('authoritativeMessageUpdate', () => {
  it('replaces the streamed draft, including in-place normalized source lines', () => {
    const draft = 'Use the package manager [1].\n\n来源：\n[1] Install Guide（参考文档）'
    const canonical = 'Use the package manager [1].\n\n来源：\n[1] Install Guide - Linux - page 12'

    const updated = authoritativeMessageUpdate(
      [{ type: 'text', text: draft, visibleLength: draft.length }],
      canonical
    )

    expect(updated.content).toBe(canonical)
    expect(updated.contentParts).toHaveLength(1)
    expect(updated.contentParts[0].text).toBe(canonical)
    expect(updated.contentParts[0].visibleLength).toBe(canonical.length)
    expect(updated.content).not.toContain('（参考文档）')
    expect(updated.content.match(/Install Guide/g)).toHaveLength(1)
  })

  it('keeps non-text parts while replacing the text part', () => {
    const canonical = '答案正文\n\n来源：\n[1] 页面'
    const updated = authoritativeMessageUpdate(
      [
        { type: 'thinking', text: '思考过程' },
        { type: 'text', text: '临时草稿' },
      ],
      canonical
    )

    expect(updated.contentParts[0].text).toBe('思考过程')
    expect(updated.contentParts[1].text).toBe(canonical)
    expect(updated.content).toBe(canonical)
  })

  it('creates a text part when none exists', () => {
    const updated = authoritativeMessageUpdate(undefined, '权威答案')
    expect(updated.content).toBe('权威答案')
    expect(updated.contentParts).toEqual([{ type: 'text', text: '权威答案', visibleLength: 4 }])
  })
})

// 修改人:祝奔；时间：2026-12-16T07:16:38.191Z；修改原因/内容：覆盖旧草稿段识别：iteration_end 关闭的正文草稿被移除，旁白与权威段保留；代码来源：AI生成
describe('draftContentSegmentIndexes', () => {
  const authoritative = '**已识别意图：接口运维排查方案**（模式 A），以下根因：\n\n来源：\n[1] 页面 - 章节'

  it('removes the span closed by iteration_end when its text is an earlier draft of the answer', () => {
    const segments = [
      { id: 'th-0', type: 'thinking', status: 'completed', text: '思考', timestamp: 0 },
      { id: 'co-0', type: 'content', status: 'completed', text: '**已识别意图：接口运维排查方案**（模式 A），以下根因：[1] 草稿来源', timestamp: 0 },
      { id: 'co-1', type: 'content', status: 'running', text: '', timestamp: 0 },
    ] as any[]

    expect(draftContentSegmentIndexes(segments, 2, authoritative)).toEqual([1])
  })

  it('keeps unrelated narration segments', () => {
    const segments = [
      { id: 'co-0', type: 'content', status: 'completed', text: '我先查一下接口日志。', timestamp: 0 },
      { id: 'co-1', type: 'content', status: 'running', text: '', timestamp: 0 },
    ] as any[]

    expect(draftContentSegmentIndexes(segments, 1, authoritative)).toEqual([])
  })

  it('never removes the authoritative segment itself', () => {
    const segments = [{ id: 'co-0', type: 'content', status: 'running', text: authoritative, timestamp: 0 }] as any[]
    expect(draftContentSegmentIndexes(segments, 0, authoritative)).toEqual([])
  })
})
