<template>
  <!-- 修改人:祝奔；时间：2026-12-09T03:44:12.722Z；修改原因/内容：第10步实现 Dify 画布自定义节点，支持分支 handle；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T07:02:18.411Z；修改原因/内容：参照 Dify React Flow 节点样式重做图标、标题、配置摘要与连接点；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T07:35:12.640Z；修改原因/内容：迭代节点改为可容纳子节点的容器样式并适配迭代入口小节点；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T09:02:17.483Z；修改原因/内容：为左右连接点补充 source/target id，使连线与节点纽带正确连接；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-10T07:37:17.236Z；修改原因/内容：节点右下角增加拖拽缩放手柄，尺寸随画布节点 style 变化；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-10T08:05:28.300Z；修改原因/内容：iteration-start 节点上方增加加号按钮，用于选择并添加迭代子节点；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-11T01:49:06.967Z；修改原因/内容：专家节点摘要显示已选专家名并补充图标配色；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：知识检索节点摘要显示已选知识库并补充图标配色；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：MCP 节点显示连接与方法摘要并补充图标配色；代码来源：AI生成 -->
  <div ref="rootEl" class="dify-node" :class="[`dify-${data.nodeType}`, { 'is-selected': selected, ...runStatusClasses }]">
    <!-- 迭代容器：只画外框和标题，子节点由 Vue Flow 按 parentNode 定位在容器内部 -->
    <template v-if="data.nodeType === 'iteration'">
      <Handle id="target" type="target" :position="Position.Left" class="dify-handle dify-handle-target dify-handle-container" />
      <div class="dify-iteration-header">
        <div class="dify-node-icon">{{ iconLetter }}</div>
        <span class="dify-node-title" :title="data.title">{{ data.title }}</span>
        <span class="dify-iteration-tag">{{ typeLabel }}</span>
      </div>
      <Handle id="source" type="source" :position="Position.Right" class="dify-handle dify-handle-source dify-handle-container" />
    </template>

    <!-- 迭代入口节点：Dify 中为 44x48 的小标记 -->
    <template v-else-if="data.nodeType === 'iteration-start'">
      <div class="dify-iteration-start-dot">▶</div>
      <button
        class="dify-iteration-add nodrag"
        :title="t('difyWorkflow.addChildNode')"
        :aria-label="t('difyWorkflow.addChildNode')"
        @pointerdown.stop
        @mousedown.stop
        @touchstart.stop
        @click.stop="requestAddChild"
      >+</button>
      <Handle id="source" type="source" :position="Position.Right" class="dify-handle dify-handle-source dify-handle-start" />
    </template>

    <template v-else>
      <Handle id="target" type="target" :position="Position.Left" class="dify-handle dify-handle-target" />

      <div class="dify-node-inner">
        <div class="dify-node-header">
          <div class="dify-node-icon">{{ iconLetter }}</div>
          <!-- 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：节点右上角显示运行状态标记；代码来源：AI生成 -->
          <span v-if="runStatusMark" class="dify-run-badge" :class="`dify-run-badge--${runStatusMark.cls}`">{{ runStatusMark.text }}</span>
          <div class="dify-node-heading">
            <div class="dify-node-title" :title="data.title">{{ data.title }}</div>
            <div class="dify-node-type">{{ typeLabel }}</div>
          </div>
        </div>
        <div v-if="summary" class="dify-node-summary" :title="summary">{{ summary }}</div>
        <div v-if="branchHandles.length" class="dify-node-branches">
          <span v-for="handle in branchHandles" :key="handle" class="dify-branch-tag">{{ handle }}</span>
        </div>
      </div>

      <template v-if="branchHandles.length">
        <Handle
          v-for="(handle, i) in branchHandles"
          :key="handle"
          :id="handle"
          type="source"
          :position="Position.Right"
          class="dify-handle dify-handle-source"
          :style="{ top: `${30 + i * 22}px` }"
        />
      </template>
      <Handle v-else id="source" type="source" :position="Position.Right" class="dify-handle dify-handle-source" />
    </template>

    <div
      v-if="resizable"
      class="dify-node-resizer nodrag"
      :title="t('difyWorkflow.resizeNode')"
      :aria-label="t('difyWorkflow.resizeNode')"
      @pointerdown.stop.prevent="startResize"
      @mousedown.stop.prevent
      @touchstart.stop.prevent
      @contextmenu.stop.prevent
      @click.stop
    ></div>
  </div>
</template>

<script setup lang="ts">
import { computed, inject, onBeforeUnmount, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { Handle, Position, useVueFlow, type NodeProps } from '@vue-flow/core'
import { difyNodeAddChildKey, difyNodeResizeKey, type DifyNodeData } from '@/composables/useDifyGraph'

const props = defineProps<NodeProps<DifyNodeData>>()
const { t } = useI18n()
const { viewport } = useVueFlow()
const applyResize = inject(difyNodeResizeKey, () => {})
const requestAddChildInPage = inject(difyNodeAddChildKey, () => {})

const rootEl = ref<HTMLElement | null>(null)
const MIN_WIDTH = 160
const MIN_HEIGHT = 64
const data = computed(() => props.data)
const selected = computed(() => props.selected)
const branchHandles = computed(() => data.value.branchHandles ?? [])
const resizable = computed(() => data.value.nodeType !== 'iteration-start')

// 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：按调试运行结果计算节点状态样式与角标；代码来源：AI生成
const runStatusClasses = computed(() => {
  const status = String(data.value.runStatus ?? '')
  return {
    'run-succeeded': status === 'SUCCEEDED' || status === 'COMPLETED',
    'run-failed': status === 'FAILED',
    'run-exception': status === 'EXCEPTION',
    'run-skipped': status === 'SKIPPED',
    'run-running': status === 'RUNNING',
  }
})

const runStatusMark = computed<{ text: string; cls: string } | null>(() => {
  const status = String(data.value.runStatus ?? '')
  if (status === 'SUCCEEDED' || status === 'COMPLETED') return { text: '✓', cls: 'ok' }
  if (status === 'FAILED') return { text: '!', cls: 'error' }
  if (status === 'EXCEPTION') return { text: '!', cls: 'warning' }
  if (status === 'SKIPPED') return { text: '–', cls: 'muted' }
  if (status === 'RUNNING') return { text: '…', cls: 'running' }
  return null
})

function requestAddChild() {
  const iterationId = String(data.value.raw?.parentId ?? props.parentNodeId ?? '')
  if (!iterationId) return
  requestAddChildInPage({ iterationId, startNodeId: props.id })
}

interface ResizeState {
  startX: number
  startY: number
  width: number
  height: number
  zoom: number
}

let resizeState: ResizeState | null = null

function startResize(event: PointerEvent) {
  const el = rootEl.value
  if (!el) return
  resizeState = {
    startX: event.clientX,
    startY: event.clientY,
    width: el.offsetWidth,
    height: el.offsetHeight,
    zoom: Math.max(0.1, Number(viewport.value?.zoom ?? 1) || 1),
  }
  window.addEventListener('pointermove', onResizeMove)
  window.addEventListener('pointerup', stopResize)
  window.addEventListener('pointercancel', stopResize)
}

function onResizeMove(event: PointerEvent) {
  if (!resizeState) return
  const width = Math.max(MIN_WIDTH, Math.round(resizeState.width + (event.clientX - resizeState.startX) / resizeState.zoom))
  const height = Math.max(MIN_HEIGHT, Math.round(resizeState.height + (event.clientY - resizeState.startY) / resizeState.zoom))
  resizeState.width = width
  resizeState.height = height
  // 拖动中只更新画布节点尺寸，松手后才写入草稿，避免每一步都触发图重建。
  applyResize({ id: props.id, width, height, persist: false })
}

function stopResize() {
  if (!resizeState) return
  window.removeEventListener('pointermove', onResizeMove)
  window.removeEventListener('pointerup', stopResize)
  window.removeEventListener('pointercancel', stopResize)
  applyResize({ id: props.id, width: resizeState.width, height: resizeState.height, persist: true })
  resizeState = null
}

onBeforeUnmount(stopResize)

const ICON_LETTERS: Record<string, string> = {
  start: 'S',
  end: 'E',
  answer: 'A',
  llm: 'AI',
  'if-else': 'IF',
  code: '</>',
  'http-request': 'HTTP',
  'template-transform': 'T',
  iteration: 'LOOP',
  'iteration-start': 'LOOP',
  'question-classifier': 'QC',
  'parameter-extractor': 'PE',
  'variable-aggregator': 'VA',
  assigner: 'AS',
  tool: 'T',
  'knowledge-retrieval': 'KB',
  'doc-extractor': 'DOC',
  agent: 'AG',
  mcp: 'MCP',
  // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批节点图标字母；代码来源：AI生成
  human: 'H',
}

const iconLetter = computed(() => ICON_LETTERS[data.value.nodeType] ?? '?')

const typeLabel = computed(() => {
  const key = `difyWorkflow.nodeTypes.${data.value.nodeType}`
  const label = t(key, '')
  return label && label !== key ? label : data.value.nodeType
})

const summary = computed(() => {
  const raw = (data.value.raw?.data ?? {}) as Record<string, any>
  switch (data.value.nodeType) {
    case 'llm': {
      const model = raw.model ?? {}
      return [model.provider, model.name].filter(Boolean).join(' / ') || data.value.nodeId
    }
    case 'http-request':
      return [raw.method ?? 'GET', raw.url].filter(Boolean).join(' ')
    case 'code':
      return String(raw.code_language ?? 'python3')
    case 'if-else':
      return `${branchHandles.value.length} ${t('difyWorkflow.branches')}`
    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批节点摘要显示指定审批人；代码来源：AI生成
    case 'human':
      return String(raw.approver ?? t('difyWorkflow.nodeTypes.human'))
    case 'iteration':
    case 'iteration-start':
      return t('difyWorkflow.nodeTypes.iteration')
    case 'template-transform':
      return t('difyWorkflow.nodeTypes.template-transform')
    case 'start':
      return t('difyWorkflow.nodeTypes.start')
    case 'end':
      return t('difyWorkflow.nodeTypes.end')
    case 'answer':
      return t('difyWorkflow.nodeTypes.answer')
    case 'agent':
      return String(raw.agent_name ?? t('difyWorkflow.nodeTypes.agent'))
    case 'knowledge-retrieval': {
      const ids = Array.isArray(raw.dataset_ids) ? raw.dataset_ids : []
      return String(raw.dataset_name ?? ids[0] ?? t('difyWorkflow.nodeTypes.knowledge-retrieval'))
    }
    case 'mcp':
      return [raw.server_name, raw.tool_name].filter(Boolean).join(' / ')
        || t('difyWorkflow.nodeTypes.mcp')
    default:
      return data.value.nodeId
  }
})
</script>

<style scoped>
.dify-node {
  position: relative; width: 100%; height: 100%; box-sizing: border-box; border-radius: 16px;
  border: 1px solid var(--mc-border-light, var(--mc-border, #ddd));
  background: var(--mc-bg-elevated, var(--mc-panel, #fff));
  box-shadow: var(--mc-shadow-soft, 0 2px 8px rgba(0,0,0,.06));
  transition: box-shadow .15s ease, border-color .15s ease;
}
.dify-node:hover { box-shadow: 0 8px 24px rgba(0,0,0,.12); }
.dify-node.is-selected { border-color: var(--mc-primary); box-shadow: 0 0 0 2px var(--mc-primary-bg); }
/* 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：调试运行状态着色：成功绿、失败红、异常橙、跳过灰、运行中脉冲；代码来源：AI生成 */
.dify-node.run-succeeded { border-color: #22c55e; background: rgba(34,197,94,.05); }
.dify-node.run-succeeded .dify-node-icon { background: #22c55e; }
.dify-node.run-failed { border-color: #ef4444; background: rgba(239,68,68,.06); box-shadow: 0 0 0 2px rgba(239,68,68,.16); }
.dify-node.run-failed .dify-node-icon { background: #ef4444; }
.dify-node.run-exception { border-color: #f59e0b; background: rgba(245,158,11,.05); }
.dify-node.run-exception .dify-node-icon { background: #f59e0b; }
.dify-node.run-skipped { border-style: dashed; opacity: .55; }
.dify-node.run-running { border-color: #3b82f6; animation: dify-run-pulse 1.2s ease-in-out infinite; }
@keyframes dify-run-pulse {
  0%, 100% { box-shadow: 0 0 0 0 rgba(59,130,246,.3); }
  50% { box-shadow: 0 0 0 6px rgba(59,130,246,0); }
}
.dify-run-badge { flex: none; width: 16px; height: 16px; border-radius: 50%; display: grid; place-items: center; font-size: 10px; font-weight: 800; color: #fff; }
.dify-run-badge--ok { background: #22c55e; }
.dify-run-badge--error { background: #ef4444; }
.dify-run-badge--warning { background: #f59e0b; }
.dify-run-badge--muted { background: var(--mc-text-tertiary, #999); }
.dify-run-badge--running { background: #3b82f6; }
.dify-node-resizer {
  position: absolute; right: -2px; bottom: -2px; z-index: 5;
  width: 12px; height: 12px; border: 1px solid var(--mc-bg-elevated, #fff);
  border-radius: 3px; background: var(--mc-primary); cursor: nwse-resize;
  opacity: 0; transition: opacity .15s ease;
}
.dify-node:hover .dify-node-resizer, .dify-node.is-selected .dify-node-resizer { opacity: .85; }
.dify-node-resizer:hover { opacity: 1; }
.dify-node-inner { border: 1px solid transparent; border-radius: 15px; padding-bottom: 8px; }
.dify-node-header { display: flex; align-items: center; gap: 8px; padding: 12px 12px 6px; }
.dify-node-icon {
  width: 24px; height: 24px; flex: none; border-radius: 8px;
  display: flex; align-items: center; justify-content: center;
  background: #2563eb; color: #fff; font-size: 10px; font-weight: 800; letter-spacing: -.02em;
}
.dify-llm .dify-node-icon { background: #6366f1; }
.dify-code .dify-node-icon, .dify-template-transform .dify-node-icon { background: #3b82f6; }
.dify-if-else .dify-node-icon, .dify-iteration .dify-node-icon, .dify-iteration-start .dify-node-icon { background: #06b6d4; font-size: 8px; }
.dify-end .dify-node-icon, .dify-answer .dify-node-icon { background: #f59e0b; }
.dify-http-request .dify-node-icon { background: #8b5cf6; font-size: 8px; }
.dify-agent .dify-node-icon { background: #0ea5e9; font-size: 8px; }
.dify-knowledge-retrieval .dify-node-icon { background: #10b981; font-size: 8px; }
.dify-mcp .dify-node-icon { background: #f43f5e; font-size: 8px; }
/* 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批节点图标配色；代码来源：AI生成 */
.dify-human .dify-node-icon { background: #eab308; font-size: 8px; }
.dify-node-heading { min-width: 0; flex: 1; }
.dify-node-title { font-size: 13px; font-weight: 700; color: var(--mc-text-primary); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.dify-node-type { font-size: 10px; color: var(--mc-text-tertiary); text-transform: uppercase; letter-spacing: .04em; }
.dify-node-summary { margin: 0 12px; padding: 6px 0 2px; font-size: 11px; color: var(--mc-text-secondary); border-top: 1px solid var(--mc-border-light); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.dify-node-branches { display: flex; flex-wrap: wrap; gap: 4px; padding: 4px 12px 0; }
.dify-branch-tag { font-size: 9px; color: #06b6d4; background: var(--mc-bg-muted); border-radius: 4px; padding: 1px 4px; }
.dify-handle.vue-flow__handle {
  width: 4px; height: 16px; min-width: 0; min-height: 0; border: 0; border-radius: 2px;
  background: var(--mc-primary); opacity: .75; transition: opacity .15s, transform .15s;
}
.dify-handle.vue-flow__handle:hover { opacity: 1; transform: translateY(-50%) scale(1.25); }
.dify-handle-target.vue-flow__handle { left: -2px; top: 50%; }
.dify-handle-source.vue-flow__handle { right: -2px; top: 50%; }

/* 迭代容器：尺寸由 DSL 的 width/height 决定，内部留给子节点定位 */
.dify-iteration { width: 100%; height: 100%; border: 1px dashed rgba(6,182,212,.6); background: rgba(6,182,212,.04); box-shadow: none; overflow: visible; }
.dify-iteration.is-selected { border-color: var(--mc-primary); box-shadow: none; }
.dify-iteration-header { display: flex; align-items: center; gap: 6px; padding: 6px 10px; border-bottom: 1px dashed rgba(6,182,212,.35); border-radius: 15px 15px 0 0; background: rgba(6,182,212,.09); }
.dify-iteration-tag { margin-left: auto; font-size: 10px; color: var(--mc-text-tertiary); }
.dify-handle-container.vue-flow__handle { top: 50%; }

/* 迭代入口：44x48 的小圆点，不遮挡容器内的第一个子节点 */
.dify-iteration-start { width: 100%; height: 100%; border: 0; border-radius: 10px; background: #06b6d4; box-shadow: none; }
.dify-iteration-start-dot { width: 100%; height: 100%; display: grid; place-items: center; color: #fff; font-size: 12px; }
.dify-iteration-add {
  position: absolute; top: -22px; left: 50%; transform: translateX(-50%); z-index: 6;
  width: 18px; height: 18px; padding: 0; display: grid; place-items: center;
  border: 1px solid var(--mc-primary); border-radius: 50%;
  background: var(--mc-bg-elevated); color: var(--mc-primary); font-size: 13px; line-height: 1; cursor: pointer;
}
.dify-iteration-add:hover { background: var(--mc-primary); color: #fff; }
.dify-handle-start.vue-flow__handle { top: 50%; width: 8px; height: 8px; border: 2px solid #06b6d4; border-radius: 50%; background: #fff; }
</style>
