// 修改人:祝奔；时间：2026-12-09T03:42:35.598Z；修改原因/内容：第10步实现 Dify 归一化图 JSON 与 vue-flow 画布的双向转换；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T03:52:04.517Z；修改原因/内容：精简原始节点/边类型以消除深层类型推断；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T07:12:36.884Z；修改原因/内容：连线改为贝塞尔曲线并支持按 id 删除连线；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T07:35:12.640Z；修改原因/内容：保留迭代节点的父子关系、相对坐标与容器尺寸，修复导入后子节点错乱；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T07:58:23.105Z；修改原因/内容：序列化时优先采用节点上已编辑的 raw，避免标题/输入变量修改被旧草稿覆盖；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T09:18:42.657Z；修改原因/内容：兼容新建流程首次添加节点时缺失 edges 字段导致的布局崩溃；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-09T09:35:08.204Z；修改原因/内容：新增复制节点方法，供画布节点右键复制使用；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T07:37:17.236Z；修改原因/内容：支持画布节点拖拽缩放，统一节点默认尺寸并把缩放结果写回归一化图 JSON；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T07:51:53.652Z；修改原因/内容：新建迭代节点时自动生成 iteration-start 子节点与迭代默认配置；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T08:05:28.300Z；修改原因/内容：iteration-start 增加添加子节点入口，并提供迭代子节点及连线的图操作方法；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T08:24:08.438Z；修改原因/内容：迭代节点默认数据增加输入变量与输出变量字段；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T08:33:40.161Z；修改原因/内容：迭代内节点变量列表限定本迭代范围并补充 item/index；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T09:00:20.232Z；修改原因/内容：删除迭代节点时清理后代及其内部连线，保存草稿时过滤悬空边；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T09:31:51.735Z；修改原因/内容：迭代节点默认数据增加 output_selector 字段；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-10T10:15:53.215Z；修改原因/内容：按服务端实际写入的变量键生成节点输出列表，修正 answer 等节点变量引用；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T01:49:06.967Z；修改原因/内容：新增 agent 专家节点默认数据，并让其输出变量列表与服务端实际写入键一致；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：新增 MCP 节点默认数据并暴露固定 result 输出键；代码来源：AI生成

import { computed, type InjectionKey, type Ref } from 'vue'
import { Position, type Connection, type Edge, type Node } from '@vue-flow/core'
import dagre from 'dagre'

export interface DifyRawNode {
  id: string
  parentId?: string
  position?: { x: number; y: number }
  positionAbsolute?: { x: number; y: number }
  width?: number
  height?: number
  zIndex?: number
  draggable?: boolean
  selectable?: boolean
  data: Record<string, unknown>
}

export interface DifyRawEdge {
  id: string
  source: string
  target: string
  sourceHandle?: string
  targetHandle?: string
  type?: string
  zIndex?: number
  data?: Record<string, unknown>
}

export interface DifyGraphRaw {
  nodes: DifyRawNode[]
  edges: DifyRawEdge[]
  viewport?: Record<string, unknown>
}

export interface DifyNormalizedGraph {
  version?: string
  importedDslVersion?: string
  app?: Record<string, unknown>
  workflow?: {
    graph?: DifyGraphRaw
    environment_variables?: Array<Record<string, unknown>>
    conversation_variables?: Array<Record<string, unknown>>
    [k: string]: unknown
  }
  _importDiagnostics?: unknown[]
  [k: string]: unknown
}

export interface DifyNodeData {
  nodeId: string
  title: string
  nodeType: string
  branchHandles: string[]
  raw: DifyRawNode
  // 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：增加调试运行状态，仅用于画布着色不写入草稿；代码来源：AI生成
  runStatus?: string
}

/** 自定义节点把尺寸变更交给画布视图处理，persist 为 true 时同步写入草稿 JSON。 */
export interface DifyNodeResizePayload {
  id: string
  width: number
  height: number
  persist: boolean
}

export const difyNodeResizeKey: InjectionKey<(payload: DifyNodeResizePayload) => void> = Symbol('dify-node-resize')

/** iteration-start 节点请求打开子节点类型选择弹框。 */
export interface DifyNodeAddChildPayload {
  iterationId: string
  startNodeId: string
}

export const difyNodeAddChildKey: InjectionKey<(payload: DifyNodeAddChildPayload) => void> = Symbol('dify-node-add-child')

const NODE_WIDTH = 240
const NODE_HEIGHT = 92

export function parseNormalizedGraph(json: string): { graph: DifyNormalizedGraph; error: string | null } {
  try {
    const parsed = (json && json.trim() ? JSON.parse(json) : {}) as DifyNormalizedGraph
    return { graph: parsed, error: null }
  } catch (e) {
    return { graph: {}, error: (e as Error).message }
  }
}

function normalizeGraphRaw(graph: DifyGraphRaw): DifyGraphRaw {
  return {
    ...graph,
    nodes: Array.isArray(graph.nodes) ? graph.nodes : [],
    edges: Array.isArray(graph.edges) ? graph.edges : [],
  }
}

function laidOut(input: DifyGraphRaw): DifyGraphRaw {
  const graph = normalizeGraphRaw(input)
  if (!graph.nodes.length) return graph
  // 迭代子节点位置是相对父容器的，不能参与 dagre 自动布局，否则会散落到画布各处。
  const roots = graph.nodes.filter((n) => !n.parentId)
  if (!roots.length) return graph
  const g = new dagre.graphlib.Graph()
  g.setGraph({ rankdir: 'LR', ranksep: 90, nodesep: 40 })
  g.setDefaultEdgeLabel(() => ({}))
  roots.forEach((n) => g.setNode(n.id, {
    width: n.width ?? NODE_WIDTH,
    height: n.height ?? NODE_HEIGHT,
  }))
  graph.edges.forEach((e) => {
    if (g.hasNode(e.source) && g.hasNode(e.target)) g.setEdge(e.source, e.target)
  })
  dagre.layout(g)
  return {
    ...graph,
    nodes: graph.nodes.map((n) => {
      if (n.parentId) return n
      if (n.position && Number.isFinite(n.position.x)) return n
      const p = g.node(n.id)
      return { ...n, position: { x: Math.round(p?.x ?? 0), y: Math.round(p?.y ?? 0) } }
    }),
  }
}

/** 归一化图 JSON → vue-flow nodes/edges。节点位置缺失时用 dagre 生成，不改写源数据。 */
export function buildGraph(json: string): {
  nodes: Node<DifyNodeData>[]
  edges: Edge[]
  parseError: string | null
} {
  const { graph, error } = parseNormalizedGraph(json)
  if (error) return { nodes: [], edges: [], parseError: error }
  const raw = laidOut(normalizeGraphRaw(graph.workflow?.graph ?? { nodes: [], edges: [] }))

  const nodes: Node<DifyNodeData>[] = raw.nodes.map((n) => {
    const nodeType = String(n.data?.type ?? 'unknown')
    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：human 节点固定生成 approve/reject 两个分支手柄；代码来源：AI生成
    const branchHandles = nodeType === 'human'
      ? ['approve', 'reject']
      : nodeType === 'if-else' && Array.isArray(n.data?.cases)
        ? (n.data!.cases as Array<Record<string, unknown>>).map((c) => String(c.case_id ?? ''))
        : []
    // 迭代入口是 44x48 的小标记，其余节点使用统一默认尺寸；显式 style 是拖拽缩放生效的前提。
    const defaultWidth = nodeType === 'iteration-start' ? 44 : NODE_WIDTH
    const defaultHeight = nodeType === 'iteration-start' ? 48 : NODE_HEIGHT
    const width = Number.isFinite(n.width) && Number(n.width) > 0 ? Number(n.width) : defaultWidth
    const height = Number.isFinite(n.height) && Number(n.height) > 0 ? Number(n.height) : defaultHeight
    const sizeStyle = { width: `${width}px`, height: `${height}px` }
    return {
      id: n.id,
      type: 'dify',
      position: { x: n.position?.x ?? 0, y: n.position?.y ?? 0 },
      ...(n.parentId ? { parentNode: n.parentId, extent: 'parent' as const } : {}),
      style: sizeStyle,
      draggable: n.draggable ?? true,
      selectable: n.selectable ?? true,
      zIndex: n.zIndex ?? (n.parentId ? 1002 : 0),
      data: {
        nodeId: n.id,
        title: String(n.data?.title ?? n.id),
        nodeType,
        branchHandles,
        raw: n,
      },
      sourcePosition: Position.Right,
      targetPosition: Position.Left,
    }
  })

  const nodeIds = new Set(raw.nodes.map((n) => String(n.id)))
  // 旧草稿中可能残留悬空边，构建画布时直接丢弃，避免再次保存时写回导致编译失败。
  const edges: Edge[] = raw.edges.filter((e) => nodeIds.has(String(e.source)) && nodeIds.has(String(e.target))).map((e) => ({
    id: e.id,
    source: e.source,
    target: e.target,
    sourceHandle: e.sourceHandle ?? 'source',
    targetHandle: e.targetHandle ?? 'target',
    type: 'default',
    zIndex: e.zIndex ?? 0,
    label: e.sourceHandle && e.sourceHandle !== 'source' ? e.sourceHandle : undefined,
    data: { raw: e },
  } as Edge))

  return { nodes, edges, parseError: null }
}

/** 把画布上的节点位置与连线写回归一化图 JSON，其余字段原样保留。 */
export function graphToJson(nodes: Node<DifyNodeData>[], edges: Edge[], json: string): string {
  const { graph } = parseNormalizedGraph(json)
  const workflow = graph.workflow ?? {}
  const originalNodes = workflow.graph?.nodes ?? []
  const nodeById = new Map(originalNodes.map((n) => [n.id, n]))

  const nextNodes: DifyRawNode[] = nodes.map((node) => {
    // node.data.raw 是画布上编辑后的权威数据；旧草稿只作为兜底，否则属性修改会被丢弃。
    const original = node.data?.raw ?? nodeById.get(node.id) ?? { id: node.id, data: { type: 'unknown' } }
    // 尺寸以画布节点 style 为准，保证拖拽缩放后的宽高不会在保存时被旧草稿覆盖。
    const style = (node.style && typeof node.style === 'object' && !Array.isArray(node.style))
      ? node.style as Record<string, unknown>
      : {}
    const width = Number.parseInt(String(style.width ?? ''), 10)
    const height = Number.parseInt(String(style.height ?? ''), 10)
    return {
      ...original,
      ...(Number.isFinite(width) ? { width } : {}),
      ...(Number.isFinite(height) ? { height } : {}),
      position: { x: Math.round(node.position.x), y: Math.round(node.position.y) },
    }
  })

  // 只保留两端节点都存在的连线，保证保存的草稿不含悬空边。
  const nextNodeIds = new Set(nextNodes.map((n) => String(n.id)))
  const nextEdges: DifyRawEdge[] = edges
    .filter((edge) => nextNodeIds.has(String(edge.source)) && nextNodeIds.has(String(edge.target)))
    .map((edge) => {
      const original = (edge.data?.raw as DifyRawEdge) ?? undefined
      return {
        ...(original ?? {}),
        id: edge.id,
        source: edge.source,
        target: edge.target,
        sourceHandle: edge.sourceHandle ?? 'source',
        targetHandle: edge.targetHandle ?? 'target',
      }
    })

  return JSON.stringify({
    ...graph,
    workflow: {
      ...workflow,
      graph: { ...(workflow.graph ?? {}), nodes: nextNodes, edges: nextEdges },
    },
  })
}

function uniqueNodeId(nodes: DifyRawNode[], prefix: string): string {
  let i = 1
  let id = `${prefix}-${i}`
  while (nodes.some((n) => n.id === id)) {
    i += 1
    id = `${prefix}-${i}`
  }
  return id
}

const DEFAULT_DATA: Record<string, Record<string, unknown>> = {
  start: { type: 'start', title: 'Start', variables: [] },
  end: { type: 'end', title: 'End', outputs: [] },
  llm: { type: 'llm', title: 'LLM', model: { provider: 'openai', name: 'gpt-4' }, prompt_template: [] },
  agent: { type: 'agent', title: 'Expert', agent_id: '', agent_name: '', prompt: '', output_format: 'text' },
  'if-else': { type: 'if-else', title: 'IF/ELSE', cases: [] },
  // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：新增人工审批节点默认数据，含产物来源、审批人与双分支；代码来源：AI生成
  human: {
    type: 'human', title: '人工审批', desc: '',
    material_selector: [], approver: '', timeout_secs: null,
    branches: ['approve', 'reject'],
  },
  code: { type: 'code', title: 'Code', code_language: 'python3', code: 'def main():\n    return {}', outputs: {}, variables: [] },
  'http-request': { type: 'http-request', title: 'HTTP', method: 'GET', url: '', headers: '{}', params: '{}' },
  // 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：新增知识检索节点默认数据，包含单条输入变量与检索配置；代码来源：AI生成
  'knowledge-retrieval': {
    type: 'knowledge-retrieval',
    title: 'Knowledge Retrieval',
    desc: '',
    dataset_ids: [],
    variables: [],
    retrieval_mode: 'multiple',
    multiple_retrieval_config: { top_k: 5, score_threshold: 0.5 },
  },
  // 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：MCP 节点默认数据保留工具 schema 快照与按参数生成的入参配置；代码来源：AI生成
  mcp: {
    type: 'mcp', title: 'MCP', desc: '',
    server_id: '', server_name: '', tool_name: '',
    tool_schema_snapshot: null, tool_parameters: {},
  },
  'template-transform': { type: 'template-transform', title: 'Template', template: '', variables: [] },
  iteration: {
    type: 'iteration',
    title: 'Iteration',
    desc: '',
    iterator_selector: [],
    output_selector: [],
    is_parallel: false,
    parallel_nums: 1,
    error_handle_mode: 'continue-on-error',
    flatten_output: true,
    variables: [],
    outputs: {},
  },
}

export function addNodeToGraph(json: string, nodeType: string, position: { x: number; y: number }): string {
  const { graph } = parseNormalizedGraph(json)
  const workflow = graph.workflow ?? {}
  const nodes = [...(workflow.graph?.nodes ?? [])]
  const id = uniqueNodeId(nodes, nodeType)
  const isIteration = nodeType === 'iteration'
  // 迭代容器默认留出放置子节点的空间，并内置 Dify 的 iteration-start 入口节点。
  const startId = isIteration ? uniqueNodeId(nodes, `${id}start`) : ''
  nodes.push({
    id,
    position,
    ...(isIteration ? { width: 480, height: 280 } : {}),
    data: {
      ...(DEFAULT_DATA[nodeType] ?? { type: nodeType, title: nodeType }),
      ...(isIteration ? { start_node_id: startId } : {}),
    },
  })
  if (isIteration) {
    nodes.push({
      id: startId,
      parentId: id,
      position: { x: 24, y: 68 },
      width: 44,
      height: 48,
      draggable: false,
      selectable: false,
      zIndex: 1002,
      data: { type: 'iteration-start', title: 'Start', isInIteration: true },
    })
  }
  return JSON.stringify({
    ...graph,
    workflow: { ...workflow, graph: { ...(workflow.graph ?? {}), nodes, edges: workflow.graph?.edges ?? [] } },
  })
}

export interface AddIterationChildOptions {
  parentId: string
  position: { x: number; y: number }
  sourceId?: string
  sourceHandle?: string
  parentWidth?: number
}

/** 在迭代容器内追加子节点，并从入口节点或当前末尾节点自动连线。 */
export function addIterationChildToGraph(json: string, nodeType: string, options: AddIterationChildOptions): string {
  const { graph } = parseNormalizedGraph(json)
  const workflow = graph.workflow ?? {}
  const nodes = [...(workflow.graph?.nodes ?? [])]
  const edges = [...(workflow.graph?.edges ?? [])]
  const id = uniqueNodeId(nodes, nodeType)
  nodes.push({
    id,
    parentId: options.parentId,
    position: options.position,
    width: NODE_WIDTH,
    height: NODE_HEIGHT,
    zIndex: 1002,
    data: { ...(DEFAULT_DATA[nodeType] ?? { type: nodeType, title: nodeType }), isInIteration: true },
  })
  if (options.sourceId) {
    edges.push({
      id: `${options.sourceId}-source-${id}-target`,
      source: options.sourceId,
      target: id,
      sourceHandle: options.sourceHandle ?? 'source',
      targetHandle: 'target',
      type: 'default',
      zIndex: 1002,
    })
  }
  if (options.parentWidth && Number.isFinite(options.parentWidth)) {
    const index = nodes.findIndex((n) => n.id === options.parentId)
    if (index >= 0) nodes[index] = { ...nodes[index], width: Math.round(options.parentWidth) }
  }
  return JSON.stringify({
    ...graph,
    workflow: { ...workflow, graph: { ...(workflow.graph ?? {}), nodes, edges } },
  })
}

/** 复制单个节点（不含连线），位置轻微偏移以便区分。 */
export function copyNodeInGraph(json: string, nodeId: string, offset = 40, suffix = ' (copy)'): string {
  const { graph } = parseNormalizedGraph(json)
  const workflow = graph.workflow ?? {}
  const nodes = [...(workflow.graph?.nodes ?? [])]
  const source = nodes.find((n) => n.id === nodeId)
  if (!source) return json
  const data = { ...(source.data ?? {}) }
  data.title = `${String(data.title ?? nodeId)}${suffix}`
  const copy: DifyRawNode = {
    ...source,
    id: uniqueNodeId(nodes, `${String(data.type ?? 'node')}-copy`),
    data,
    position: {
      x: (source.position?.x ?? 0) + offset,
      y: (source.position?.y ?? 0) + offset,
    },
  }
  delete copy.positionAbsolute
  return JSON.stringify({
    ...graph,
    workflow: { ...workflow, graph: { ...(workflow.graph ?? {}), nodes: [...nodes, copy], edges: workflow.graph?.edges ?? [] } },
  })
}

export function connectNodes(json: string, connection: Connection): string {
  const { graph } = parseNormalizedGraph(json)
  const workflow = graph.workflow ?? {}
  const edges = [...(workflow.graph?.edges ?? [])]
  const id = `${connection.source}-${connection.sourceHandle ?? 'source'}-${connection.target}-${connection.targetHandle ?? 'target'}`
  if (!edges.some((e) => e.id === id)) {
    edges.push({
      id,
      source: connection.source,
      target: connection.target,
      sourceHandle: connection.sourceHandle ?? 'source',
      targetHandle: connection.targetHandle ?? 'target',
      type: 'default',
    })
  }
  return JSON.stringify({
    ...graph,
    workflow: { ...workflow, graph: { ...(workflow.graph ?? {}), edges } },
  })
}

export function deleteNodeFromGraph(json: string, nodeId: string): string {
  const { graph } = parseNormalizedGraph(json)
  const workflow = graph.workflow ?? {}
  const allNodes = workflow.graph?.nodes ?? []
  // 迭代容器需连同所有后代一起删除，否则后代之间的连线会残留为悬空边。
  const removedIds = new Set<string>()
  const collect = (id: string) => {
    if (removedIds.has(id)) return
    removedIds.add(id)
    allNodes.filter((n) => String(n.parentId ?? '') === id).forEach((child) => collect(String(child.id)))
  }
  collect(nodeId)
  const nodes = allNodes.filter((n) => !removedIds.has(String(n.id)))
  const edges = (workflow.graph?.edges ?? []).filter((e) => !removedIds.has(String(e.source)) && !removedIds.has(String(e.target)))
  return JSON.stringify({
    ...graph,
    workflow: { ...workflow, graph: { ...(workflow.graph ?? {}), nodes, edges } },
  })
}

/** 删除单条连线，保留节点与其它连线。 */
export function deleteEdgeFromGraph(json: string, edgeId: string): string {
  const { graph } = parseNormalizedGraph(json)
  const workflow = graph.workflow ?? {}
  const edges = (workflow.graph?.edges ?? []).filter((e) => e.id !== edgeId)
  return JSON.stringify({
    ...graph,
    workflow: { ...workflow, graph: { ...(workflow.graph ?? {}), edges } },
  })
}

export interface VariableOption {
  selector: string
  label: string
  group: string
}

/** 与服务端各节点实际写入变量池的输出键保持一致，避免界面展示运行时不存在的变量。 */
export function nodeOutputKeys(node: DifyRawNode): string[] {
  const data = node.data ?? {}
  const type = String(data.type ?? '')
  const fields = new Set<string>()
  const outputs = data.outputs
  if (Array.isArray(outputs)) {
    outputs.forEach((o: any) => {
      const name = o?.variable ?? o?.name ?? o?.value_selector?.[1]
      if (name) fields.add(String(name))
    })
  } else if (outputs && typeof outputs === 'object') {
    Object.keys(outputs).forEach((key) => fields.add(key))
  }
  // start 的输入变量会作为节点输出写入；其它节点的 variables 是入参，不能当作输出。
  if (type === 'start' && Array.isArray(data.variables)) {
    data.variables.forEach((v: any) => {
      const name = v?.variable ?? v?.name
      if (name) fields.add(String(name))
    })
  }
  const addAll = (keys: string[]) => keys.forEach((key) => fields.add(key))
  switch (type) {
    case 'answer': addAll(['answer', 'files']); break
    // 修改人:祝奔；时间：2026-12-17T06:24:10.890Z；修改原因/内容：LLM 开启结构化输出时把 schema 字段名并入输出键，供下游节点输入变量选择器检索；代码来源：AI生成
    case 'llm':
      addAll(['text'])
      if (data.structured_output_enabled === true && data.structured_output && typeof data.structured_output === 'object' && !Array.isArray(data.structured_output)) {
        const structured = data.structured_output as Record<string, any>
        // Dify DSL 的 structured_output 可能是 { schema: { properties: {...} } }，也可能是字段平铺的对象。
        const nested = structured.schema?.properties
        const source = nested && typeof nested === 'object' ? nested : structured
        Object.keys(source).forEach((key) => {
          if (key !== 'enabled' && key !== 'schema' && key !== 'properties' && key !== 'type') fields.add(key)
        })
      }
      break
    case 'agent':
      addAll(['text', 'answer', 'thinking'])
      if (data.output_format === 'json') fields.add('json')
      break
    case 'if-else': addAll(['result', 'selected_case_id']); break
    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批节点输出键与服务端对齐，供下游专家引用；代码来源：AI生成
    case 'human': addAll(['material', 'material_text', 'decision', 'comment', 'decided_by']); break
    case 'http-request': addAll(['status_code', 'body', 'headers', 'json']); break
    // 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：输出键与服务端知识检索节点的 result/text/count 对齐；代码来源：AI生成
    case 'knowledge-retrieval': addAll(['result', 'text', 'count']); break
    // 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：MCP 节点出参固定为 result JSON 数组；代码来源：AI生成
    case 'mcp': addAll(['result']); break
    case 'iteration': addAll(['item', 'index', 'output']); break
    case 'template-transform': addAll(['output']); break
    case 'code': if (!fields.size) addAll(['result']); break
    case 'question-classifier': addAll(['answer', 'category_name', 'category_id']); break
    case 'variable-aggregator': addAll(['output']); break
    case 'list-operator': addAll(['result', 'first_record', 'last_record']); break
    case 'start': addAll(['query', 'conversation_id', 'user_id']); break
    default: break
  }
  if (!fields.size) addAll(['text', 'output'])
  return Array.from(fields)
}

/** 变量选择器数据源：上游节点输出 + sys/env/conversation；迭代内节点仅限本迭代范围。 */
export function listVariableOptions(json: string, selectedNodeId?: string): VariableOption[] {
  const { graph } = parseNormalizedGraph(json)
  const workflow = graph.workflow ?? {}
  const nodes = workflow.graph?.nodes ?? []
  const edges = workflow.graph?.edges ?? []
  const selected = nodes.find((n) => n.id === selectedNodeId)
  const iterationId = selected?.parentId ? String(selected.parentId) : ''
  const scoped = iterationId
    ? nodes.filter((n) => String(n.parentId ?? '') === iterationId && n.data?.type !== 'iteration-start')
    : nodes
  const scopedIds = new Set(scoped.map((n) => String(n.id)))
  const upstreamIds = new Set(
    edges.filter((e) => e.target === selectedNodeId && scopedIds.has(String(e.source))).map((e) => String(e.source)))

  const options: VariableOption[] = []
  if (iterationId) {
    const iteration = nodes.find((n) => n.id === iterationId)
    const title = String(iteration?.data?.title ?? iterationId)
    options.push({ selector: `${iterationId}.item`, label: `${title} · item`, group: 'upstream' })
    options.push({ selector: `${iterationId}.index`, label: `${title} · index`, group: 'upstream' })
  }
  scoped.filter((n) => upstreamIds.has(String(n.id))).forEach((n) => {
    const title = String(n.data?.title ?? n.id)
    nodeOutputKeys(n).forEach((field) => {
      options.push({ selector: `${n.id}.${field}`, label: `${title} · ${field}`, group: 'upstream' })
    })
  })
  if (!iterationId) {
    ;['query', 'conversation_id', 'user_id'].forEach((key) =>
      options.push({ selector: `sys.${key}`, label: `sys.${key}`, group: 'system' }))
    ;(workflow.environment_variables ?? []).forEach((v) => {
      const name = String(v.name ?? '')
      if (name) options.push({ selector: `env.${name}`, label: `env.${name}`, group: 'environment' })
    })
    ;(workflow.conversation_variables ?? []).forEach((v) => {
      const name = String(v.name ?? '')
      if (name) options.push({ selector: `conversation.${name}`, label: `conversation.${name}`, group: 'conversation' })
    })
  }
  return options
}

export function useDifyGraph(jsonRef: Ref<string>) {
  const parsed = computed(() => buildGraph(jsonRef.value))
  return parsed
}
