// 修改人:祝奔；时间：2026-12-09T03:56:00.000Z；修改原因/内容：第10步增加 Dify 画布图转换单元测试；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T05:57:57.377Z；修改原因/内容：第12步修正可空 data 断言；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T07:12:36.884Z；修改原因/内容：覆盖曲线连线类型与连线删除；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T07:35:12.640Z；修改原因/内容：覆盖迭代父子节点与相对坐标保留；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T07:58:23.105Z；修改原因/内容：覆盖节点属性修改序列化不被旧草稿覆盖；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T09:18:42.657Z；修改原因/内容：覆盖新建流程无 edges 时添加节点与布局；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T09:35:08.204Z；修改原因/内容：覆盖复制节点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T13:46:12.508Z；修改原因/内容：覆盖条件分支变量序列化保留；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T07:51:53.652Z；修改原因/内容：覆盖新建迭代节点自带 iteration-start 子节点；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T08:05:28.300Z；修改原因/内容：覆盖迭代子节点与自动连线的图操作；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T08:24:08.438Z；修改原因/内容：覆盖迭代节点默认输入输出变量；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T08:33:40.161Z；修改原因/内容：覆盖迭代内变量选项范围与 item/index；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T09:00:20.232Z；修改原因/内容：覆盖删除迭代节点与悬空边清理；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T10:15:53.215Z；修改原因/内容：覆盖 answer 节点真实输出键；代码来源：AI生成

import { describe, expect, it } from 'vitest'
import {
  addIterationChildToGraph,
  addNodeToGraph,
  buildGraph,
  connectNodes,
  copyNodeInGraph,
  deleteEdgeFromGraph,
  deleteNodeFromGraph,
  graphToJson,
  listVariableOptions,
} from '../useDifyGraph'

const sample = JSON.stringify({
  version: '0.6.0',
  app: { name: 'echo', mode: 'workflow' },
  workflow: {
    environment_variables: [{ name: 'API_KEY', secret: true }],
    conversation_variables: [{ name: 'topic' }],
    graph: {
      nodes: [
        { id: 'start-1', data: { type: 'start', title: 'Start' }, position: { x: 10, y: 20 } },
        { id: 'end-1', data: { type: 'end', title: 'End' } },
        {
          id: 'branch-1',
          data: {
            type: 'if-else',
            title: 'Branch',
            cases: [{ case_id: 'yes' }, { case_id: 'no' }],
          },
        },
      ],
      edges: [{ id: 'e1', source: 'start-1', target: 'branch-1', sourceHandle: 'source' }],
    },
  },
})

describe('Dify graph canvas helpers', () => {
  it('builds nodes, edges and branch handles from normalized graph JSON', () => {
    const result = buildGraph(sample)
    expect(result.parseError).toBeNull()
    expect(result.nodes).toHaveLength(3)
    expect(result.edges).toHaveLength(1)
    expect(result.edges[0].type).toBe('default')
    const branch = result.nodes.find((n) => n.id === 'branch-1')
    expect(branch?.data?.branchHandles).toEqual(['yes', 'no'])
    expect(result.nodes.find((n) => n.id === 'end-1')?.position.x).toBeGreaterThan(0)
  })

  it('round-trips positions and connections without losing other workflow fields', () => {
    const built = buildGraph(sample)
    built.nodes[0].position = { x: 120, y: 240 }
    const json = graphToJson(built.nodes, built.edges, sample)
    const parsed = JSON.parse(json)
    expect(parsed.workflow.graph.nodes[0].position).toEqual({ x: 120, y: 240 })
    expect(parsed.workflow.environment_variables).toHaveLength(1)
    expect(parsed.app.name).toBe('echo')

    const connected = JSON.parse(connectNodes(json, {
      source: 'branch-1',
      target: 'end-1',
      sourceHandle: 'yes',
      targetHandle: 'target',
    }))
    expect(connected.workflow.graph.edges).toHaveLength(2)
    expect(connected.workflow.graph.edges[1].sourceHandle).toBe('yes')
  })

  it('adds and deletes nodes with their edges', () => {
    const added = JSON.parse(addNodeToGraph(sample, 'code', { x: 300, y: 300 }))
    expect(added.workflow.graph.nodes).toHaveLength(4)
    const codeNode = added.workflow.graph.nodes.find((n: any) => n.data.type === 'code')
    expect(codeNode.id).toBeTruthy()

    const deleted = JSON.parse(deleteNodeFromGraph(JSON.stringify(added), 'start-1'))
    expect(deleted.workflow.graph.nodes).toHaveLength(3)
    expect(deleted.workflow.graph.edges).toHaveLength(0)
  })

  it('copies a node with a new id and offset position', () => {
    const copied = JSON.parse(copyNodeInGraph(sample, 'start-1', 40, ' (copy)'))
    expect(copied.workflow.graph.nodes).toHaveLength(4)
    const clone = copied.workflow.graph.nodes.find((n: any) => n.id !== 'start-1' && n.data.type === 'start')
    expect(clone.id).not.toBe('start-1')
    expect(clone.data.title).toBe('Start (copy)')
    expect(clone.position).toEqual({ x: 50, y: 60 })
  })

  it('handles a brand new draft without an edges array', () => {
    const withNode = addNodeToGraph('{}', 'start', { x: 120, y: 80 })
    expect(JSON.parse(withNode).workflow.graph.edges).toEqual([])
    const built = buildGraph(withNode)
    expect(built.parseError).toBeNull()
    expect(built.nodes).toHaveLength(1)
    expect(built.edges).toHaveLength(0)

    const missingEdges = JSON.stringify({
      workflow: { graph: { nodes: [{ id: 'start-1', data: { type: 'start', title: 'Start' } }] } },
    })
    expect(buildGraph(missingEdges).nodes).toHaveLength(1)
  })

  it('persists edited node data such as start variables', () => {
    const built = buildGraph(sample)
    const start = built.nodes.find((n) => n.id === 'start-1')
    if (!start) throw new Error('start node missing')
    const variables = [{ label: '患者信息', variable: 'input_json', type: 'string', required: true }]
    const nodeData = start.data!
    nodeData.raw = {
      ...nodeData.raw,
      data: { ...nodeData.raw.data, variables },
    }

    const json = graphToJson(built.nodes, built.edges, sample)
    const parsed = JSON.parse(json)
    expect(parsed.workflow.graph.nodes.find((n: any) => n.id === 'start-1').data.variables).toEqual(variables)

    const rebuilt = buildGraph(json)
    expect(rebuilt.nodes.find((n) => n.id === 'start-1')?.data?.raw?.data?.variables).toEqual(variables)
  })

  it('keeps iteration parent/child structure and relative positions', () => {
    const iteration = JSON.stringify({
      workflow: {
        graph: {
          nodes: [
            { id: 'iter-1', data: { type: 'iteration', title: '迭代' }, position: { x: 100, y: 100 }, width: 600, height: 160, zIndex: 1 },
            { id: 'iter-1start', parentId: 'iter-1', data: { type: 'iteration-start', title: '' }, position: { x: 24, y: 68 }, width: 44, height: 48, draggable: false, selectable: false },
            { id: 'child-1', parentId: 'iter-1', data: { type: 'code', title: '子节点' }, position: { x: 128, y: 68 }, width: 242, height: 52 },
          ],
          edges: [{ id: 'ie', source: 'iter-1start', target: 'child-1', zIndex: 1002 }],
        },
      },
    })
    const built = buildGraph(iteration)
    const parent = built.nodes.find((n) => n.id === 'iter-1')
    const child = built.nodes.find((n) => n.id === 'child-1')
    const start = built.nodes.find((n) => n.id === 'iter-1start')
    expect(parent?.style).toEqual({ width: '600px', height: '160px' })
    expect(child?.parentNode).toBe('iter-1')
    expect(child?.position).toEqual({ x: 128, y: 68 })
    expect(start?.draggable).toBe(false)
    expect(built.edges[0].zIndex).toBe(1002)
  })

  it('creates an iteration node with a built-in iteration-start child', () => {
    const added = JSON.parse(addNodeToGraph('{}', 'iteration', { x: 200, y: 120 }))
    const graphNodes = added.workflow.graph.nodes
    const parent = graphNodes.find((n: any) => n.data.type === 'iteration')
    const start = graphNodes.find((n: any) => n.data.type === 'iteration-start')
    expect(parent).toBeTruthy()
    expect(parent.data.start_node_id).toBe(start.id)
    expect(parent.width).toBe(480)
    expect(parent.data.variables).toEqual([])
    expect(parent.data.outputs).toEqual({})
    expect(start.parentId).toBe(parent.id)
    expect(start.position).toEqual({ x: 24, y: 68 })
    expect(start.draggable).toBe(false)

    const built = buildGraph(JSON.stringify(added))
    expect(built.nodes).toHaveLength(2)
    expect(built.nodes.find((n) => n.id === start.id)?.parentNode).toBe(parent.id)
  })

  it('adds an iteration child node with an automatic edge', () => {
    const withIteration = addNodeToGraph('{}', 'iteration', { x: 100, y: 100 })
    const rawNodes = JSON.parse(withIteration).workflow.graph.nodes
    const parent = rawNodes.find((n: any) => n.data.type === 'iteration')
    const start = rawNodes.find((n: any) => n.data.type === 'iteration-start')
    const added = JSON.parse(addIterationChildToGraph(withIteration, 'code', {
      parentId: parent.id,
      position: { x: 128, y: 68 },
      sourceId: start.id,
      parentWidth: 600,
    }))
    const child = added.workflow.graph.nodes.find((n: any) => n.data.type === 'code')
    expect(child.parentId).toBe(parent.id)
    expect(child.data.isInIteration).toBe(true)
    expect(added.workflow.graph.edges).toHaveLength(1)
    expect(added.workflow.graph.edges[0].source).toBe(start.id)
    expect(added.workflow.graph.nodes.find((n: any) => n.id === parent.id).width).toBe(600)
  })

  it('deletes iteration descendants together with their internal edges', () => {
    const iteration = JSON.stringify({
      workflow: {
        graph: {
          nodes: [
            { id: 'iter-1', data: { type: 'iteration', title: 'Loop' }, position: { x: 0, y: 0 } },
            { id: 'iter-1start', parentId: 'iter-1', data: { type: 'iteration-start' }, position: { x: 24, y: 68 } },
            { id: 'inner-1', parentId: 'iter-1', data: { type: 'code', title: 'Inner' }, position: { x: 128, y: 68 } },
            { id: 'outer-1', data: { type: 'start', title: 'Start' }, position: { x: 800, y: 0 } },
          ],
          edges: [
            { id: 'ie1', source: 'iter-1start', target: 'inner-1' },
            { id: 'ie2', source: 'outer-1', target: 'inner-1' },
          ],
        },
      },
    })
    const deleted = JSON.parse(deleteNodeFromGraph(iteration, 'iter-1'))
    expect(deleted.workflow.graph.nodes.map((n: any) => n.id)).toEqual(['outer-1'])
    expect(deleted.workflow.graph.edges).toEqual([])
  })

  it('ignores dangling edges when building and saving a graph', () => {
    const dangling = JSON.stringify({
      workflow: {
        graph: {
          nodes: [{ id: 'a', data: { type: 'start', title: 'Start' }, position: { x: 0, y: 0 } }],
          edges: [{ id: 'bad', source: 'a', target: 'missing' }],
        },
      },
    })
    const built = buildGraph(dangling)
    expect(built.edges).toHaveLength(0)
    const saved = JSON.parse(graphToJson(built.nodes, built.edges, dangling))
    expect(saved.workflow.graph.edges).toEqual([])
  })

  it('deletes a single edge without dropping nodes', () => {
    const connected = JSON.parse(connectNodes(sample, {
      source: 'branch-1',
      target: 'end-1',
      sourceHandle: 'yes',
      targetHandle: 'target',
    }))
    const deleted = JSON.parse(deleteEdgeFromGraph(JSON.stringify(connected), 'e1'))
    expect(deleted.workflow.graph.nodes).toHaveLength(3)
    expect(deleted.workflow.graph.edges).toHaveLength(1)
    expect(deleted.workflow.graph.edges[0].source).toBe('branch-1')
  })

  it('persists condition selectors and variable values', () => {
    const withCases = JSON.stringify({
      workflow: {
        graph: {
          nodes: [{
            id: 'branch-1',
            position: { x: 10, y: 20 },
            data: {
              type: 'if-else',
              title: 'Branch',
              cases: [{
                id: 'case-1',
                case_id: 'true',
                conditions: [{
                  id: 'cond-1',
                  variable_selector: ['code-1', 'model'],
                  comparison_operator: '=',
                  value: '{{#start-1.userinput#}}',
                }],
              }],
            },
          }],
          edges: [],
        },
      },
    })
    const built = buildGraph(withCases)
    const saved = JSON.parse(graphToJson(built.nodes, built.edges, withCases))
    const condition = saved.workflow.graph.nodes[0].data.cases[0].conditions[0]
    expect(condition.variable_selector).toEqual(['code-1', 'model'])
    expect(condition.value).toBe('{{#start-1.userinput#}}')
  })

  it('exposes runtime output keys for answer nodes', () => {
    const json = JSON.stringify({
      workflow: {
        graph: {
          nodes: [
            { id: 'answer-1', data: { type: 'answer', title: 'Reply' }, position: { x: 0, y: 0 } },
            { id: 'end-1', data: { type: 'end', title: 'End' }, position: { x: 300, y: 0 } },
          ],
          edges: [{ id: 'e1', source: 'answer-1', target: 'end-1' }],
        },
      },
    })
    const selectors = listVariableOptions(json, 'end-1').map((o) => o.selector)
    expect(selectors).toContain('answer-1.answer')
    expect(selectors).toContain('answer-1.files')
    expect(selectors).not.toContain('answer-1.output')
  })

  it('limits variable options to the current iteration scope', () => {
    const scoped = JSON.stringify({
      workflow: {
        environment_variables: [{ name: 'API_KEY', secret: true }],
        conversation_variables: [{ name: 'topic' }],
        graph: {
          nodes: [
            { id: 'iter-1', data: { type: 'iteration', title: 'Loop' }, position: { x: 0, y: 0 } },
            { id: 'iter-1start', parentId: 'iter-1', data: { type: 'iteration-start' }, position: { x: 24, y: 68 } },
            { id: 'inner-1', parentId: 'iter-1', data: { type: 'code', title: 'Inner' }, position: { x: 128, y: 68 } },
            { id: 'inner-2', parentId: 'iter-1', data: { type: 'end', title: 'InnerEnd' }, position: { x: 400, y: 68 } },
            { id: 'outer-1', data: { type: 'llm', title: 'Outer' }, position: { x: 800, y: 0 } },
          ],
          edges: [{ id: 'ie', source: 'inner-1', target: 'inner-2' }],
        },
      },
    })
    const selectors = listVariableOptions(scoped, 'inner-2').map((o) => o.selector)
    expect(selectors).toContain('iter-1.item')
    expect(selectors).toContain('iter-1.index')
    expect(selectors.some((s) => s.startsWith('inner-1.'))).toBe(true)
    expect(selectors.some((s) => s.startsWith('iter-1start.'))).toBe(false)
    expect(selectors.some((s) => s.startsWith('outer-1.'))).toBe(false)
    expect(selectors.some((s) => s.startsWith('sys.'))).toBe(false)
    expect(selectors.some((s) => s.startsWith('env.'))).toBe(false)
  })

  it('lists upstream and reserved variable selectors', () => {
    const options = listVariableOptions(sample, 'branch-1')
    expect(options.some((o) => o.group === 'upstream' && o.selector.startsWith('start-1.'))).toBe(true)
    expect(options.some((o) => o.selector === 'sys.query')).toBe(true)
    expect(options.some((o) => o.selector === 'env.API_KEY')).toBe(true)
    expect(options.some((o) => o.selector === 'conversation.topic')).toBe(true)
  })
})
