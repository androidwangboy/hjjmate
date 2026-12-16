import { describe, expect, it } from 'vitest'
import { buildGeneratedFileNameMap, isSafeFileUrl, linkifyGeneratedFileUrls } from '../generatedFileLinks'

// 修改人:祝奔；时间：2026-12-16T08:19:01.357Z；修改原因/内容：测试用例对齐后端 generatedFiles 的 filename 字段，并补充带 context path 的绝对链接场景；代码来源：AI生成
const FILES = [
  { filename: '智能体技术培训_红色版.pptx', url: 'http://chatai3.91xxkj.com/hjjmate/api/v1/files/generated/ac38623b-7ed8-41f5-a80a-1e6761240ae0' },
  { filename: 'report.docx', url: '/api/v1/files/generated/11111111-2222-3333-4444-555555555555' },
]

describe('isSafeFileUrl', () => {
  it('accepts only http(s) URLs and non-protocol-relative absolute paths', () => {
    expect(isSafeFileUrl('https://example.com/report.pdf')).toBe(true)
    expect(isSafeFileUrl('http://localhost/api/v1/files/generated/abc')).toBe(true)
    expect(isSafeFileUrl('/api/v1/files/generated/abc')).toBe(true)
    expect(isSafeFileUrl('//evil.example/payload')).toBe(false)
    expect(isSafeFileUrl('javascript:alert(1)')).toBe(false)
    expect(isSafeFileUrl('data:text/html,unsafe')).toBe(false)
    expect(isSafeFileUrl('file:///tmp/private')).toBe(false)
    expect(isSafeFileUrl('downloads/report.pdf')).toBe(false)
  })
})

describe('buildGeneratedFileNameMap', () => {
  it('maps ids from absolute and relative urls', () => {
    const map = buildGeneratedFileNameMap(FILES)
    expect(map.get('ac38623b-7ed8-41f5-a80a-1e6761240ae0')).toBe('智能体技术培训_红色版.pptx')
    expect(map.get('11111111-2222-3333-4444-555555555555')).toBe('report.docx')
  })

  it('tolerates junk input', () => {
    expect(buildGeneratedFileNameMap(null).size).toBe(0)
    expect(buildGeneratedFileNameMap([{ name: 'x' }, { url: '/api/v1/files/generated/abc' }]).size).toBe(0)
  })

  it('maps ids from absolute urls carrying a context path', () => {
    const map = buildGeneratedFileNameMap([
      { filename: '首次护理记录单.json', url: 'http://chatai3.91xxkj.com/hjjmate/api/v1/files/generated/7919f3d4-3616-4564-b06f-8733690d8548' },
    ])
    expect(map.get('7919f3d4-3616-4564-b06f-8733690d8548')).toBe('首次护理记录单.json')
  })

  it('still accepts the legacy name field', () => {
    const map = buildGeneratedFileNameMap([{ name: 'legacy.docx', url: '/api/v1/files/generated/abc' }])
    expect(map.get('abc')).toBe('legacy.docx')
  })
})

describe('linkifyGeneratedFileUrls', () => {
  const names = buildGeneratedFileNameMap(FILES)

  it('wraps a bare absolute url with context path glued to Chinese text', () => {
    const text = '下载链接：http://chatai3.91xxkj.com/hjjmate/api/v1/files/generated/ac38623b-7ed8-41f5-a80a-1e6761240ae0（有效期为 7 天）'
    expect(linkifyGeneratedFileUrls(text, names)).toBe(
      '下载链接：[智能体技术培训_红色版.pptx](http://chatai3.91xxkj.com/hjjmate/api/v1/files/generated/ac38623b-7ed8-41f5-a80a-1e6761240ae0)（有效期为 7 天）',
    )
  })

  it('wraps a bare relative url', () => {
    expect(linkifyGeneratedFileUrls('见 /api/v1/files/generated/11111111-2222-3333-4444-555555555555', names))
      .toBe('见 [report.docx](/api/v1/files/generated/11111111-2222-3333-4444-555555555555)')
  })

  it('leaves an existing markdown link untouched', () => {
    const text = '[自定义标题](/api/v1/files/generated/11111111-2222-3333-4444-555555555555)'
    expect(linkifyGeneratedFileUrls(text, names)).toBe(text)
  })

  it('leaves angle-bracket autolinks untouched', () => {
    const text = '<http://localhost:55793/api/v1/files/generated/ac38623b-7ed8-41f5-a80a-1e6761240ae0>'
    expect(linkifyGeneratedFileUrls(text, names)).toBe(text)
  })

  it('leaves unknown ids untouched', () => {
    const text = '/api/v1/files/generated/99999999-0000-0000-0000-000000000000'
    expect(linkifyGeneratedFileUrls(text, names)).toBe(text)
  })

  it('short-circuits when there is nothing to do', () => {
    expect(linkifyGeneratedFileUrls('普通文本', names)).toBe('普通文本')
    expect(linkifyGeneratedFileUrls('有 url /api/v1/files/generated/abc', new Map())).toBe('有 url /api/v1/files/generated/abc')
  })
})
