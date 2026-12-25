<template>
  <!-- 修改人:祝奔；时间：2026-12-09T03:44:33.736Z；修改原因/内容：第10步实现 Dify 专用工作流画布页面；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T03:45:14.052Z；修改原因/内容：修正 API 类型导入来源；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T03:47:53.978Z；修改原因/内容：修正事件签名、组件导入来源与可空数据访问；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T03:49:48.405Z；修改原因/内容：显式标注选中节点类型并保护可空 data；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T03:50:44.732Z；修改原因/内容：显式标注变量分组返回类型以消除深层类型推断；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T03:53:17.269Z；修改原因/内容：画布节点数组改用宽松类型规避 vue-flow 深层泛型推断；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T03:55:31.350Z；修改原因/内容：边数组同样改用宽松类型；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T06:10:54.243Z；修改原因/内容：默认卡片列表、创建入口、卡片悬浮操作菜单与仅 yml 文件导入；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T06:39:06.350Z；修改原因/内容：统一知识库风格卡片与按钮、移除页头说明、增加名称检索与分页；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T07:02:18.411Z；修改原因/内容：编辑页顶部居中显示名称、移除保存信息、画布与节点参照 Dify React Flow 呈现；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T07:12:36.884Z；修改原因/内容：连线改为曲线、画布右键添加节点、连线右键删除；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T07:52:09.317Z；修改原因/内容：精简右侧检查器并增加开始节点输入变量的弹框新增与编辑；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T08:18:44.902Z；修改原因/内容：参照 Dify 节点面板按节点类型展示并允许编辑对应属性；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T08:32:10.774Z；修改原因/内容：输入/输出变量由 JSON 文本框改为可增删编辑的列表；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T08:46:31.529Z；修改原因/内容：变量引用改为按节点标题检索上级节点变量，界面显示标题.字段、存储保持原 selector；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T09:35:08.204Z；修改原因/内容：移除顶部删除节点按钮，改为节点右键编辑/复制/删除；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T09:52:16.338Z；修改原因/内容：增加调试按钮与右侧对话式调试抽屉，按开始节点输入变量生成表单；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T10:06:41.275Z；修改原因/内容：调试前自动保存草稿并编译，仅在无错误诊断时打开抽屉；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T10:22:53.614Z；修改原因/内容：LLM 节点模型改为已启用模型下拉选择，温度限制 0-1 步长 0.1；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T10:34:27.896Z；修改原因/内容：模型下拉数据源改为 /models/active-model，显示 providerId/modelName；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T10:48:16.225Z；修改原因/内容：LLM 提示词消息支持插入上级节点输出变量引用；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T10:59:33.482Z；修改原因/内容：输出变量新增时生成默认唯一名称，避免空 key 被过滤导致新增无效；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T11:14:52.706Z；修改原因/内容：条件分支改为可视化条件编辑，支持常量与上级节点变量作为判断值；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T11:30:18.449Z；修改原因/内容：判断值增加变量/常量单选，修复常量值显示 [object Object]；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T11:38:07.912Z；修改原因/内容：修复判断符号下拉写入事件对象导致修改后不显示的问题；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T11:44:31.260Z；修改原因/内容：条件分支删除按钮文案调整为删除条件；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T11:50:12.338Z；修改原因/内容：删除按钮改为删除整个条件分支（case）；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T12:02:44.617Z；修改原因/内容：条件变量下拉增加新增变量入口，创建后自动选中；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T12:18:52.104Z；修改原因/内容：新增条件分支生成唯一 case_id 并补连线，判断值变量模式支持插入上级出参；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T12:32:19.756Z；修改原因/内容：判断值变量模式改为直接展示上级节点出参列表，移除新建开始变量入口；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T12:47:31.885Z；修改原因/内容：点击变量单选强制打开出参列表，并在无连线时展示画布其他节点变量；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T13:02:44.518Z；修改原因/内容：判断值变量模式改为下拉框选择上级节点输出，常量模式保持输入框；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T13:12:36.281Z；修改原因/内容：条件删除按钮恢复为仅删除当前条件，不影响整个分支；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T13:22:09.374Z；修改原因/内容：切换变量模式时写入变量引用初值，确保判断值渲染为下拉框；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T13:30:41.826Z；修改原因/内容：判断值变量下拉优先按已知上级节点输出解析回显；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-09T13:46:12.508Z；修改原因/内容：条件变量选择写入改用当前行索引，避免选择器串到旧条件；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-10T07:37:17.236Z；修改原因/内容：接入自定义节点缩放回调，拖拽后把节点宽高持久化到草稿 JSON；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-10T08:05:28.300Z；修改原因/内容：接入 iteration-start 加号按钮，弹框选择节点类型并追加迭代子节点；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-10T08:16:18.774Z；修改原因/内容：新建工作流保存含开始节点的初始草稿，首次进入直接显示画布；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-10T08:24:08.438Z；修改原因/内容：迭代节点属性参照 code 节点增加输入变量与输出变量编辑；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-10T08:33:40.161Z；修改原因/内容：迭代内节点的变量选择限定本迭代范围，并加入 item/index 默认变量；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-10T09:05:03.126Z；修改原因/内容：answer 节点回复内容支持插入上级输出变量引用；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-10T09:11:09.856Z；修改原因/内容：迭代输入改为上级数组变量选择器，避免 iterator_selector 为空导致运行失败；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-10T09:31:51.735Z；修改原因/内容：新增迭代输出变量配置，选择迭代内节点输出作为每次迭代结果；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-10T10:15:53.215Z；修改原因/内容：节点输出变量列表改用服务端真实输出键，避免引用不存在的 output；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-11T01:04:47.792Z；修改原因/内容：移除迭代节点属性面板中已不需要的输入变量与输出变量配置项；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-11T01:49:06.967Z；修改原因/内容：新增专家节点：已启用专家下拉、用户提示词插入变量与输出格式配置；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：知识检索节点属性改为知识库单选、单条输入变量与中文检索模式；代码来源：AI生成 -->
  <!-- 修改人:祝奔；时间：2026-12-11T07:03:08.745Z；修改原因/内容：修正知识库下拉受控属性以回显已选知识库；代码来源：AI生成 -->
  <div class="mc-page-shell" @click="closeMenus">
    <div class="mc-page-frame">
      <div class="mc-page-inner dify-page">
        <div class="mc-page-header dify-header">
          <div v-if="view === 'list'" class="library-search">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
            <input
              v-model="searchInput"
              type="text"
              :placeholder="t('difyWorkflow.searchPlaceholder')"
              class="library-search-input"
            />
            <button v-if="searchInput" class="library-search-clear" @click="searchInput = ''">✕</button>
          </div>
          <div class="header-actions">
            <button class="btn-ghost" @click="reload">{{ t('difyWorkflow.refresh') }}</button>
            <template v-if="view === 'list'">
              <button class="btn-ghost" @click="openGlobalImport">{{ t('difyWorkflow.import') }}</button>
              <button class="btn-primary" @click="openCreate">{{ t('difyWorkflow.create') }}</button>
            </template>
            <button v-else class="btn-ghost" @click="backToList">{{ t('difyWorkflow.backToList') }}</button>
          </div>
        </div>

        <div v-if="view === 'list'" class="card-list">
          <div class="list-toolbar mc-surface-card">
            <div class="library-count">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><line x1="3" y1="9" x2="21" y2="9"/><line x1="9" y1="21" x2="9" y2="9"/></svg>
              {{ t('difyWorkflow.defined', { count: filtered.length }) }}
            </div>
          </div>
          <div class="workflow-cards">
            <div
              v-for="wf in pagedWorkflows"
              :key="wf.id"
              class="workflow-card mc-surface-card"
              role="button"
              tabindex="0"
              @click="openWorkflow(wf)"
              @keydown.enter.prevent="openWorkflow(wf)"
              @keydown.space.prevent="openWorkflow(wf)"
            >
              <div class="card-top">
                <!-- 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：有自定义图标时展示 SkillIcon，否则回退名称首字；代码来源：AI生成 -->
                <div class="card-icon" :style="cardIconStyle(wf)">
                  <SkillIcon v-if="wf.icon" :value="wf.icon" :size="24" :fallback="cardInitial(wf)" />
                  <template v-else>{{ cardInitial(wf) }}</template>
                </div>
                <div class="card-top-meta">
                  <!-- 修改人:祝奔；时间：2026-12-16T02:12:15.564Z；修改原因/内容：当前登录人对该工作流有待审批时显示冒泡提醒及个数，点击直达审批；代码来源：AI生成 -->
                  <span
                    v-if="pendingApprovalCount(wf)"
                    class="card-approval-badge"
                    :title="t('difyWorkflow.cardApprovalBadge', { count: pendingApprovalCount(wf) })"
                    @click.stop="openWorkflowApprovals(wf)"
                  >
                    <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
                    {{ pendingApprovalCount(wf) > 99 ? '99+' : pendingApprovalCount(wf) }}
                  </span>
                  <!-- 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：卡片展示发布/未发布修改状态；代码来源：AI生成 -->
                  <span v-if="wf.latestRevisionId" class="card-status" :class="{ 'card-status--dirty': Boolean(wf.dirty) }">
                    {{ Boolean(wf.dirty) ? t('difyWorkflow.dirtyBadge') : t('difyWorkflow.publishedBadge') }}
                  </span>
                  <span v-else class="card-status card-status--draft">{{ t('difyWorkflow.draftBadge') }}</span>
                  <span class="card-mode">{{ modeLabel(wf.mode) }}</span>
                </div>
              </div>
              <div class="card-body">
                <h3 class="card-name">{{ wf.name || t('difyWorkflow.unnamed') }}</h3>
                <p class="card-desc" :class="{ 'card-desc--muted': !wf.description }">
                  {{ wf.description || t('difyWorkflow.noDescription') }}
                </p>
              </div>
              <div class="card-footer">
                <div class="card-meta">
                  <span>{{ t('difyWorkflow.lastModifiedBy') }}: {{ wf.updatedBy || t('difyWorkflow.notModified') }}</span>
                  <span :title="formatTime(wf.updateTime)">{{ formatRelativeTime(wf.updateTime) }}</span>
                </div>
                <div class="card-menu-anchor" :class="{ 'menu-open': openMenuId === wf.id }" @click.stop>
                  <button
                    class="card-menu-trigger"
                    :aria-label="t('difyWorkflow.moreActions')"
                    @click.stop="toggleMenu(wf.id)"
                  >⋯</button>
                  <div v-if="openMenuId === wf.id" class="card-menu">
                    <button @click.stop="editWorkflow(wf)">{{ t('difyWorkflow.actions.edit') }}</button>
                    <button @click.stop="copyWorkflow(wf)">{{ t('difyWorkflow.actions.copy') }}</button>
                    <button @click.stop="openCardImport(wf)">{{ t('difyWorkflow.actions.importDsl') }}</button>
                    <!-- 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：运行记录入口移至画布顶部，卡片菜单不再展示；代码来源：AI生成 -->
                    <button class="danger" @click.stop="deleteWorkflow(wf)">{{ t('difyWorkflow.actions.delete') }}</button>
                  </div>
                </div>
              </div>
            </div>
            <div v-if="!filtered.length" class="cards-empty mc-surface-card">
              {{ searchInput ? t('difyWorkflow.noMatch') : t('difyWorkflow.listEmpty') }}
            </div>
          </div>
          <div class="card-pager">
            <McPagination
              v-model:page="page"
              v-model:size="size"
              :total="filtered.length"
              :sizes="[10, 20, 50]"
            />
          </div>
        </div>

        <div v-else-if="selected" class="dify-grid">
          <section class="dify-editor">
            <div class="editor-title-bar">
              <div class="editor-title-name">{{ selected.name || t('difyWorkflow.unnamed') }}</div>
              <div v-if="selected.description" class="editor-title-desc">{{ selected.description }}</div>
              <!-- 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：编辑器标题区展示当前草稿与发布版本的状态；代码来源：AI生成 -->
              <div class="editor-status-row">
                <span class="publish-badge" :class="{ 'publish-badge--dirty': isDirty, 'publish-badge--draft': !selected.latestRevisionId }">
                  {{ publishBadgeText }}
                </span>
              </div>
            </div>
            <header class="editor-header">
              <div class="editor-actions">
                <!-- 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：移除顶部添加节点/保存草稿/编译按钮，调试改为保存调试（先保存草稿、再编译、最后调试）；代码来源：AI生成 -->
                <button class="btn-ghost" :disabled="busy || Boolean(viewingRevision)" @click="openDebug">{{ t('difyWorkflow.saveDebug') }}</button>
                <!-- 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：有调试轨迹时允许清除画布运行标记；代码来源：AI生成 -->
                <button v-if="hasRunTrace" class="btn-ghost" @click="clearRunTrace">{{ t('difyWorkflow.clearTrace') }}</button>
                <!-- 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：新增发布按钮，将编译通过的草稿固化为线上版本；代码来源：AI生成 -->
                <button class="btn-primary" :disabled="busy || !selected?.draftJson || Boolean(viewingRevision)" @click="openPublish">{{ t('difyWorkflow.publish') }}</button>
                <button class="btn-ghost" :disabled="busy || Boolean(viewingRevision)" @click="exportDsl">{{ t('difyWorkflow.export') }}</button>
                <!-- 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：画布顶部增加运行记录入口，默认查询近7天；代码来源：AI生成 -->
                <button class="btn-ghost" :disabled="busy" @click="openRunHistory(selected)">{{ t('difyWorkflow.actions.runHistory') }}</button>
                <!-- 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：画布顶部增加版本历史入口；代码来源：AI生成 -->
                <button class="btn-ghost" :disabled="busy" @click="openVersionHistory()">{{ t('difyWorkflow.versionHistory') }}</button>
                <!-- 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：画布顶部增加人工审批待办入口；代码来源：AI生成 -->
                <!-- 修改人:祝奔；时间：2026-12-25T10:49:19.186Z；修改原因/内容：画布顶部审核入口按当前打开的工作流 id 过滤待审批；代码来源：AI生成 -->
                <button class="btn-ghost" @click="openApprovals(selected?.id ?? null, selected?.name ?? '')">{{ t('difyWorkflow.approvals') }}</button>
              </div>
            </header>

            <div class="editor-stats">
              <span>{{ t('difyWorkflow.nodes') }}: {{ nodes.length }}</span>
              <span>{{ t('difyWorkflow.edges') }}: {{ edges.length }}</span>
            </div>

            <div class="dify-canvas-wrap">
              <!-- 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：查看历史版本时画布只读，避免误改草稿；代码来源：AI生成 -->
              <VueFlow
                v-if="nodes.length"
                ref="flowRef"
                id="dify-canvas"
                class="dify-canvas"
                :nodes="nodes"
                :edges="edges"
                :node-types="nodeTypes"
                :nodes-draggable="!canvasReadonly"
                :nodes-connectable="!canvasReadonly"
                :elements-selectable="true"
                :pan-on-drag="true"
                :zoom-on-scroll="true"
                :min-zoom="0.25"
                :max-zoom="1.8"
                :default-edge-options="defaultEdgeOptions"
                fit-view-on-init
                @node-click="onNodeClick"
                @node-drag-stop="onNodeDragStop"
                @connect="onConnect"
                @pane-click="onPaneClick"
                @pane-context-menu="onPaneContextMenu"
                @node-context-menu="onNodeContextMenu"
                @edge-context-menu="onEdgeContextMenu"
              >
                <Background :gap="[14, 14]" :size="2" color="var(--mc-border-light)" />
                <Controls show-zoom show-fit-view show-interactive />
              </VueFlow>
              <!-- 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：历史版本查看态提示与返回草稿入口；代码来源：AI生成 -->
              <div v-if="viewingRevision" class="version-view-banner">
                <span>{{ t('difyWorkflow.versionViewing', { v: `v${viewingRevision.revision}` }) }}</span>
                <button class="link-btn" @click="backToDraft()">{{ t('difyWorkflow.versionBackToDraft') }}</button>
              </div>
              <div v-if="!viewingRevision && !nodes.length" class="canvas-empty">{{ t('difyWorkflow.listEmpty') }}</div>
              <div
                v-if="canvasMenu"
                class="canvas-context-menu"
                :style="{ left: `${canvasMenu.x}px`, top: `${canvasMenu.y}px` }"
                @click.stop
                @contextmenu.prevent
              >
                <template v-if="canvasMenu.kind === 'add'">
                  <div class="context-menu-title">{{ t('difyWorkflow.addNode') }}</div>
                  <button v-for="type in addableTypes" :key="type" @click="addNodeAtMenu(type)">
                    + {{ nodeTypeLabel(type) }}
                  </button>
                </template>
                <template v-else-if="canvasMenu.kind === 'node'">
                  <div class="context-menu-title">{{ t('difyWorkflow.properties') }}</div>
                  <button @click="editNodeAtMenu">{{ t('difyWorkflow.editNode') }}</button>
                  <button @click="copyNodeAtMenu">{{ t('difyWorkflow.copyNode') }}</button>
                  <button class="danger" @click="deleteNodeAtMenu">{{ t('difyWorkflow.deleteNode') }}</button>
                </template>
                <template v-else>
                  <div class="context-menu-title">{{ t('difyWorkflow.edgeActions') }}</div>
                  <button class="danger" @click="deleteEdgeAtMenu">{{ t('difyWorkflow.deleteEdge') }}</button>
                </template>
              </div>
            </div>

            <div class="diagnostics">
              <div class="diag-title">{{ t('difyWorkflow.diagnostics') }}</div>
              <div v-if="!diagnostics.length" class="diag-empty">{{ t('difyWorkflow.noDiagnostics') }}</div>
              <div v-for="(diag, i) in diagnostics" :key="i" class="diag-row" :class="diag.severity.toLowerCase()">
                <span class="diag-code">[{{ diag.code }}]</span>
                <!-- 修改人:祝奔；时间：2026-12-17T04:46:41.455Z；修改原因/内容：诊断列表优先展示节点标题，缺失时回退节点 id；代码来源：AI生成 -->
                <span v-if="diag.nodeTitle || diag.nodeId" class="diag-node">{{ diag.nodeTitle || diag.nodeId }}</span>
                <span class="diag-msg">{{ diag.message }}</span>
              </div>
            </div>
          </section>

          <!-- 修改人:祝奔；时间：2026-12-14T09:32:41.000Z；修改原因/内容：历史版本节点属性只读展示，允许选中节点查看；代码来源：AI生成 -->
          <aside v-if="selectedNode" class="dify-inspector" :class="{ 'dify-inspector--readonly': canvasReadonly }">
            <fieldset class="inspector-fieldset" :disabled="canvasReadonly">
            <div class="inspector-title">{{ t('difyWorkflow.properties') }}</div>
            <label class="field">
              <span>{{ t('difyWorkflow.nodeTitle') }}</span>
              <input v-model="selectedNodeTitle" @change="applyNodeMeta" />
            </label>
            <label class="field">
              <span>{{ t('difyWorkflow.nodeType') }}</span>
              <input :value="selectedNode.data?.nodeType" disabled />
            </label>
            <template v-if="selectedNode.data?.nodeType === 'start'">
              <div class="inspector-title sub with-action">
                <span>{{ t('difyWorkflow.startVariables') }}</span>
                <button class="link-btn" @click="openAddVariable">+ {{ t('difyWorkflow.addVariable') }}</button>
              </div>
              <div v-if="!startVariables.length" class="diag-empty var-empty">{{ t('difyWorkflow.noVariables') }}</div>
              <div v-for="(v, i) in startVariables" :key="`${v.variable}-${i}`" class="start-var-row" @click="openEditVariable(i)">
                <div class="start-var-line">
                  <span class="start-var-label">{{ v.label || t('difyWorkflow.unnamed') }}</span>
                  <!-- 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：开始变量列表展示 file 类型文案；代码来源：AI生成 -->
                  <span class="start-var-type">{{ v.type === 'file' ? t('difyWorkflow.variableFile') : v.type === 'number' ? t('difyWorkflow.variableNumber') : t('difyWorkflow.variableString') }}</span>
                </div>
                <div class="start-var-meta">
                  <code>{{ v.variable }}</code>
                  <span v-if="v.required">{{ t('difyWorkflow.variableRequired') }}</span>
                  <button class="row-delete" :title="t('difyWorkflow.deleteVariable')" @click.stop="deleteVariable(i)">✕</button>
                </div>
              </div>
            </template>

            <div class="inspector-title sub">{{ t('difyWorkflow.fields.desc') }}</div>
            <textarea class="desc-input" rows="2" :value="nodeDescription" @change="onNodeDescriptionChange" />

            <template v-if="nodeFields.length">
              <div class="inspector-title sub">{{ t('difyWorkflow.properties') }}</div>
              <template v-for="field in nodeFields" :key="field.path">
                <label v-if="field.type === 'text' || field.type === 'number'" class="field">
                  <span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span>
                  <input
                    :type="field.type === 'number' ? 'number' : 'text'"
                    :value="fieldValue(field)"
                    :min="field.min"
                    :max="field.max"
                    :step="field.step"
                    @change="onFieldInput(field, $event)"
                  />
                </label>
                <label v-else-if="field.type === 'textarea'" class="field">
                  <span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span>
                  <textarea rows="5" :value="fieldValue(field)" @change="onFieldInput(field, $event)" />
                </label>
                <label v-else-if="field.type === 'model'" class="field">
                  <span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span>
                  <select :value="modelSelectValue()" @change="onModelSelect">
                    <option value="" disabled>{{ t('difyWorkflow.fields.model') }}</option>
                    <option v-for="opt in modelSelectOptions" :key="opt.value" :value="opt.value">{{ opt.label }}</option>
                  </select>
                </label>
                <label v-else-if="field.type === 'kb'" class="field">
                  <span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span>
                  <el-select
                    :model-value="kbSelectValue(field)"
                    filterable
                    clearable
                    :placeholder="t('difyWorkflow.fields.kbPlaceholder')"
                    @change="onKbSelect(field, $event)"
                  >
                    <el-option v-for="kb in kbOptions" :key="kb.id" :label="kb.name" :value="String(kb.id)" />
                  </el-select>
                </label>
                <label v-else-if="field.type === 'localizedSelect'" class="field">
                  <span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span>
                  <select :value="fieldValue(field)" @change="onFieldInput(field, $event)">
                    <option v-for="opt in field.options ?? []" :key="opt" :value="opt">
                      {{ t(`difyWorkflow.fields.${field.labelKeys?.[opt] ?? opt}`) }}
                    </option>
                  </select>
                </label>
                <label v-else-if="field.type === 'select'" class="field">
                  <span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span>
                  <select :value="fieldValue(field)" @change="onFieldInput(field, $event)">
                    <option v-for="opt in field.options" :key="opt" :value="opt">{{ opt }}</option>
                  </select>
                </label>
                <label v-else-if="field.type === 'boolean'" class="check-field">
                  <input type="checkbox" :checked="Boolean(fieldValue(field))" @change="onFieldInput(field, $event)" />
                  {{ t(`difyWorkflow.fields.${field.key}`) }}
                </label>
                <div v-else-if="field.type === 'vars'" class="var-editor">
                  <div class="field"><span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span></div>
                  <div v-for="(row, idx) in variableRows(field)" :key="idx" class="var-editor-row">
                    <input
                      :value="row.__key ?? row.variable ?? row.name ?? ''"
                      :placeholder="t('difyWorkflow.fields.fieldName')"
                      @change="updateVariableRow(field, idx, isMapField(field) ? '__key' : 'variable', $event)"
                    />
                    <select
                      :value="row.value_type ?? row.type ?? 'string'"
                      @change="updateVariableRow(field, idx, isMapField(field) ? 'type' : 'value_type', $event)"
                    >
                      <option v-for="opt in variableTypeOptions" :key="opt" :value="opt">{{ opt }}</option>
                    </select>
                    <div v-if="!isMapField(field)" class="selector-combo">
                      <input
                        :value="selectorMenuIndex === idx ? selectorSearch : selectorLabel(row.value_selector)"
                        :placeholder="t('difyWorkflow.fields.fieldSelector')"
                        @focus="openSelectorMenu(field, idx)"
                        @input="onSelectorSearch($event)"
                        @click.stop
                      />
                      <div v-if="selectorMenuIndex === idx" class="selector-menu" @click.stop>
                        <div v-if="!filteredSelectorOptions.length" class="diag-empty">{{ t('difyWorkflow.fields.noMatchingNodes') }}</div>
                        <button
                          v-for="opt in filteredSelectorOptions"
                          :key="`${opt.nodeId}-${opt.field}`"
                          :title="opt.label"
                          @click="chooseSelectorOption(opt)"
                        >{{ opt.label }}</button>
                      </div>
                    </div>
                    <button class="row-delete" :title="t('difyWorkflow.deleteVariable')" @click="deleteVariableRow(field, idx)">✕</button>
                  </div>
                  <button
                    v-if="!field.maxRows || variableRows(field).length < field.maxRows"
                    class="link-btn"
                    @click="addVariableRow(field)"
                  >+ {{ t('difyWorkflow.addVariable') }}</button>
                </div>
                <div v-else-if="field.type === 'selector'" class="selector-field">
                  <div class="field"><span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span></div>
                  <div class="prompt-insert">
                    <button class="link-btn" @click.stop="openPickMenu(field)">{{ t('difyWorkflow.fields.selectVariable') }}</button>
                    <div v-if="pickMenuOpen && pickField?.path === field.path" class="selector-menu" @click.stop>
                      <input
                        v-model="pickSearch"
                        :placeholder="t('difyWorkflow.fields.fieldSelector')"
                        @keydown.esc="pickMenuOpen = false"
                      />
                      <div v-if="!filteredPickOptions.length" class="diag-empty">{{ t('difyWorkflow.fields.noMatchingNodes') }}</div>
                      <button
                        v-for="opt in filteredPickOptions"
                        :key="`${opt.nodeId}-${opt.field}`"
                        @click="choosePickOption(opt)"
                      >{{ opt.label }}</button>
                    </div>
                  </div>
                  <input class="selector-value" :value="selectorLabel(fieldValue(field))" disabled />
                </div>
                <label v-else-if="field.type === 'agent'" class="field">
                  <span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span>
                  <select :value="String(fieldValue(field) ?? '')" @change="onAgentSelect($event)">
                    <option value="" disabled>{{ t('difyWorkflow.fields.selectAgent') }}</option>
                    <option
                      v-for="opt in expertOptions"
                      :key="opt.id"
                      :value="String(opt.id)"
                      :title="opt.description || opt.name"
                    >{{ opt.name }}</option>
                  </select>
                </label>
                <!-- 修改人:祝奔；时间：2026-12-15T04:05:00.000Z；修改原因/内容：审批人下拉单选，数据来自工作区成员接口；代码来源：AI生成 -->
                <label v-else-if="field.type === 'approver'" class="field">
                  <span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span>
                  <el-select
                    :model-value="String(fieldValue(field) ?? '')"
                    filterable
                    clearable
                    :placeholder="t('difyWorkflow.fields.selectApprover')"
                    @change="onApproverSelect(field, $event)"
                  >
                    <el-option
                      v-for="opt in approverOptions"
                      :key="String(opt.userId)"
                      :label="opt.nickname ? `${opt.nickname} (${opt.username})` : opt.username"
                      :value="opt.username"
                    />
                  </el-select>
                </label>
                <!-- 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：新增 MCP 节点级联配置：连接下拉、工具单选与按 schema 生成的入参编辑；代码来源：AI生成 -->
                <label v-else-if="field.type === 'mcpServer'" class="field">
                  <span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span>
                  <el-select
                    :model-value="String(fieldValue(field) ?? '')"
                    filterable
                    clearable
                    :placeholder="t('difyWorkflow.fields.selectMcpServer')"
                    @change="onMcpServerSelect(field, $event)"
                  >
                    <el-option
                      v-for="opt in mcpServerOptions"
                      :key="String(opt.id)"
                      :label="opt.name"
                      :value="String(opt.id)"
                    />
                  </el-select>
                </label>
                <label v-else-if="field.type === 'mcpTool'" class="field">
                  <span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span>
                  <el-select
                    :model-value="String(fieldValue(field) ?? '')"
                    filterable
                    clearable
                    :disabled="!mcpServerSelected"
                    :placeholder="mcpServerSelected ? t('difyWorkflow.fields.selectMcpTool') : t('difyWorkflow.fields.selectMcpServer')"
                    @change="onMcpToolSelect(field, $event)"
                  >
                    <el-option
                      v-for="opt in mcpToolOptions"
                      :key="opt.name"
                      :label="opt.name"
                      :value="opt.name"
                      :title="opt.description || opt.name"
                    />
                  </el-select>
                  <span v-if="mcpServerSelected && !mcpToolOptions.length" class="mcp-hint">{{ t('difyWorkflow.fields.noMcpTools') }}</span>
                </label>
                <div v-else-if="field.type === 'mcpArgs'" class="mcp-args-editor">
                  <div class="field"><span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span></div>
                  <div v-if="!mcpArgRows.length" class="diag-empty">{{ t('difyWorkflow.fields.mcpParamsEmpty') }}</div>
                  <div v-for="(row, idx) in mcpArgRows" :key="row.name" class="mcp-arg-row">
                    <div class="mcp-arg-head">
                      <span class="mcp-arg-name" :title="row.description">{{ row.name }}<em v-if="row.required"> *</em></span>
                      <span class="mcp-arg-type">{{ row.type }}</span>
                    </div>
                    <div v-if="row.description" class="mcp-arg-desc" :title="row.description">{{ row.description }}</div>
                    <div class="mcp-arg-modes" @click.stop>
                      <label>
                        <input type="radio" :name="`mcp-arg-mode-${idx}`" :checked="row.value_type === 'constant'" @change="setMcpArgMode(idx, 'constant')" />
                        {{ t('difyWorkflow.fields.constant') }}
                      </label>
                      <label>
                        <input type="radio" :name="`mcp-arg-mode-${idx}`" :checked="row.value_type === 'variable'" @change="setMcpArgMode(idx, 'variable')" />
                        {{ t('difyWorkflow.fields.variable') }}
                      </label>
                    </div>
                    <input
                      v-if="row.value_type === 'constant' && !row.enum?.length"
                      class="mcp-arg-value"
                      :value="mcpArgValueText(row.value)"
                      :placeholder="row.type"
                      @change="onMcpArgConstant(idx, $event)"
                    />
                    <select
                      v-else-if="row.value_type === 'constant'"
                      class="mcp-arg-value"
                      :value="String(row.value ?? '')"
                      @change="onMcpArgConstant(idx, $event)"
                    >
                      <option v-for="v in row.enum" :key="String(v)" :value="String(v)">{{ String(v) }}</option>
                    </select>
                    <div v-else class="selector-combo">
                      <input
                        :value="mcpArgMenuIndex === idx ? mcpArgSearch : selectorLabel(row.value_selector)"
                        :placeholder="t('difyWorkflow.fields.fieldSelector')"
                        @focus="openMcpArgMenu(idx)"
                        @input="onMcpArgSearch($event)"
                        @click.stop
                      />
                      <div v-if="mcpArgMenuIndex === idx" class="selector-menu" @click.stop>
                        <input v-model="mcpArgSearch" :placeholder="t('difyWorkflow.fields.fieldSelector')" />
                        <div v-if="!filteredMcpArgOptions.length" class="diag-empty">{{ t('difyWorkflow.fields.noMatchingNodes') }}</div>
                        <button
                          v-for="opt in filteredMcpArgOptions"
                          :key="`${opt.nodeId}-${opt.field}`"
                          @click="chooseMcpArgVariable(idx, opt)"
                        >{{ opt.label }}</button>
                      </div>
                    </div>
                  </div>
                </div>
                <div v-else-if="field.type === 'textWithVars'" class="template-editor">
                  <div class="field"><span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span></div>
                  <div class="prompt-insert">
                    <button class="link-btn" @click.stop="openAnswerVarMenu">{{ t('difyWorkflow.fields.insertVariable') }}</button>
                    <div v-if="answerVarMenuOpen" class="selector-menu" @click.stop>
                      <input
                        v-model="answerVarSearch"
                        :placeholder="t('difyWorkflow.fields.fieldSelector')"
                        @keydown.esc="answerVarMenuOpen = false"
                      />
                      <div v-if="!filteredAnswerVarOptions.length" class="diag-empty">{{ t('difyWorkflow.fields.noMatchingNodes') }}</div>
                      <button
                        v-for="opt in filteredAnswerVarOptions"
                        :key="`${opt.nodeId}-${opt.field}`"
                        @click="insertAnswerVariable(field, opt)"
                      >{{ opt.label }}</button>
                    </div>
                  </div>
                  <textarea rows="6" :value="fieldValue(field)" @change="onFieldInput(field, $event)" @click.stop />
                </div>
                <div v-else-if="field.type === 'conditions'" class="condition-editor">
                  <div class="field"><span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span></div>
                  <div v-for="(c, ci) in conditionCases(field)" :key="c.id ?? ci" class="condition-case">
                    <!-- 修改人:祝奔；时间：2026-12-14T07:52:13.714Z；修改原因/内容：分支标题展示并可切换多条件的 AND/OR 组合方式；代码来源：AI生成 -->
                    <div class="condition-case-title">
                      <span>{{ c.case_id || `${t('difyWorkflow.fields.cases')} ${ci + 1}` }}</span>
                      <select
                        class="condition-logic-select"
                        :value="caseLogicValue(c)"
                        :title="t('difyWorkflow.fields.logicalOperator')"
                        @click.stop
                        @change="updateCaseOperator(field, Number(ci), $event)"
                      >
                        <option value="and">{{ t('difyWorkflow.fields.opAnd') }}</option>
                        <option value="or">{{ t('difyWorkflow.fields.opOr') }}</option>
                      </select>
                    </div>
                    <div v-for="(cond, idx) in (c.conditions ?? [])" :key="cond.id ?? idx" class="condition-row">
                      <div class="selector-combo">
                        <input
                          :value="selectorLabel(cond.variable_selector)"
                          :placeholder="t('difyWorkflow.fields.fieldSelector')"
                          @focus="openConditionMenu('left', Number(ci), Number(idx))"
                          @input="onConditionSearch($event)"
                          @click.stop
                        />
                        <div
                          v-if="conditionMenu?.kind === 'left' && conditionMenu.caseIndex === Number(ci) && conditionMenu.condIndex === Number(idx)"
                          class="selector-menu"
                          @click.stop
                        >
                          <input v-model="conditionSearch" :placeholder="t('difyWorkflow.fields.fieldSelector')" />
                          <div v-if="!filteredConditionOptions.length" class="diag-empty">{{ t('difyWorkflow.fields.noMatchingNodes') }}</div>
                          <button v-for="opt in filteredConditionOptions" :key="`${opt.nodeId}-${opt.field}`" @click="chooseConditionVariable(field, Number(ci), Number(idx), opt)">{{ opt.label }}</button>
                        </div>
                      </div>
                      <select
                        :value="cond.comparison_operator ?? '='"
                        :title="t('difyWorkflow.fields.conditionOperator')"
                        @change="onConditionOperatorChange(field, Number(ci), Number(idx), $event)"
                      >
                        <option v-for="op in conditionOperatorOptions" :key="op.value" :value="op.value">{{ op.label }}</option>
                      </select>
                      <div class="condition-value">
                        <div class="value-mode" @click.stop>
                          <label>
                            <input
                              type="radio"
                              :name="`value-mode-${ci}-${idx}`"
                              :checked="isVariableValue(cond.value)"
                              @change="setConditionValueMode(field, Number(ci), Number(idx), 'variable')"
                            />
                            {{ t('difyWorkflow.fields.variable') }}
                          </label>
                          <label>
                            <input
                              type="radio"
                              :name="`value-mode-${ci}-${idx}`"
                              :checked="!isVariableValue(cond.value)"
                              @change="setConditionValueMode(field, Number(ci), Number(idx), 'constant')"
                            />
                            {{ t('difyWorkflow.fields.constant') }}
                          </label>
                        </div>
                        <select
                          v-if="isVariableValue(cond.value)"
                          :value="conditionValueSelectValue(cond.value)"
                          :title="t('difyWorkflow.fields.selectUpstreamOutput')"
                          @change="onConditionValueSelectChange(field, Number(ci), Number(idx), $event)"
                        >
                          <option value="" disabled>{{ t('difyWorkflow.fields.selectUpstreamOutput') }}</option>
                          <option
                            v-for="opt in selectorOptions"
                            :key="`${opt.nodeId}-${opt.field}`"
                            :value="opt.value"
                          >{{ opt.label }}</option>
                        </select>
                        <input
                          v-else
                          :value="conditionValueText(cond.value)"
                          :placeholder="t('difyWorkflow.fields.conditionValue')"
                          @change="onConditionValueChange(field, Number(ci), Number(idx), $event)"
                          @click.stop
                        />
                      </div>
                      <!-- 修改人:祝奔；时间：2026-12-14T07:46:12.379Z；修改原因/内容：最后一个条件的删除按钮提示改为删除整个分支；代码来源：AI生成 -->
                      <button class="row-delete" :title="(c.conditions ?? []).length <= 1 ? t('difyWorkflow.fields.deleteCase') : t('difyWorkflow.fields.deleteCondition')" @click="deleteCondition(field, Number(ci), Number(idx))">✕</button>
                    </div>
                    <button class="link-btn" @click="addCondition(field, Number(ci))">+ {{ t('difyWorkflow.fields.addCondition') }}</button>
                  </div>
                  <button class="link-btn" @click="addConditionCase(field)">+ {{ t('difyWorkflow.fields.addCase') }}</button>
                </div>
                <label v-else-if="field.type === 'json'" class="field">
                  <span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span>
                  <textarea rows="4" :value="fieldJsonValue(field)" @change="onJsonFieldChange(field, $event)" />
                </label>
                <div v-else-if="field.type === 'prompts'" class="prompt-fields">
                  <div class="field"><span>{{ t(`difyWorkflow.fields.${field.key}`) }}</span></div>
                  <div v-for="(p, idx) in promptItems" :key="idx" class="prompt-item">
                    <div class="prompt-item-head">
                      <select :value="p.role" @change="updatePrompt(idx, 'role', $event)">
                        <option value="system">system</option>
                        <option value="user">user</option>
                        <option value="assistant">assistant</option>
                      </select>
                      <div class="prompt-insert">
                        <button class="link-btn" @click.stop="openPromptMenu(idx)">{{ t('difyWorkflow.fields.insertVariable') }}</button>
                        <div v-if="promptMenuIndex === idx" class="selector-menu" @click.stop>
                          <input
                            v-model="promptSearch"
                            :placeholder="t('difyWorkflow.fields.fieldSelector')"
                            @keydown.esc="promptMenuIndex = null"
                          />
                          <div v-if="!filteredPromptOptions.length" class="diag-empty">{{ t('difyWorkflow.fields.noMatchingNodes') }}</div>
                          <button
                            v-for="opt in filteredPromptOptions"
                            :key="`${opt.nodeId}-${opt.field}`"
                            @click="insertPromptVariable(idx, opt)"
                          >{{ opt.label }}</button>
                        </div>
                      </div>
                      <button class="link-btn" @click="removePrompt(idx)">{{ t('difyWorkflow.fields.removePrompt') }}</button>
                    </div>
                    <!-- 修改人:祝奔；时间：2026-12-18T00:00:00.000Z；修改原因/内容：记录提示词光标位置，供插入变量时定位；代码来源：AI生成 -->
                    <textarea
                      rows="3"
                      :value="p.text"
                      @change="updatePrompt(idx, 'text', $event)"
                      @click="rememberPromptCursor(idx, $event)"
                      @keyup="rememberPromptCursor(idx, $event)"
                      @select="rememberPromptCursor(idx, $event)"
                      @blur="rememberPromptCursor(idx, $event)"
                    />
                  </div>
                  <button class="link-btn" @click="addPrompt">+ {{ t('difyWorkflow.fields.addPrompt') }}</button>
                </div>
              </template>
            </template>

            <div class="inspector-title sub">{{ t('difyWorkflow.variables') }}</div>
            <div class="var-groups">
              <div v-for="group in groupedVariables" :key="group.key" class="var-group">
                <div class="var-group-title">{{ group.label }}</div>
                <button
                  v-for="opt in group.options"
                  :key="opt.selector"
                  class="var-option"
                  :title="t('difyWorkflow.copy')"
                  @click="copySelector(opt.selector)"
                >
                  {{ opt.label }}
                </button>
              </div>
            </div>
            </fieldset>
          </aside>
        </div>
      </div>
    </div>

    <div v-if="createOpen" class="modal-backdrop" @click.self="createOpen = false">
      <div class="modal">
        <div class="modal-title">{{ t('difyWorkflow.createTitle') }}</div>
        <label class="field">
          <span>{{ t('difyWorkflow.nodeTitle') }}</span>
          <input v-model="newWorkflow.name" :placeholder="t('difyWorkflow.namePlaceholder')" />
        </label>
        <label class="field">
          <span>{{ t('difyWorkflow.descPlaceholder') }}</span>
          <textarea v-model="newWorkflow.description" rows="4" />
        </label>
        <label class="field">
          <span>{{ t('difyWorkflow.modeWorkflow') }}</span>
          <select v-model="newWorkflow.mode">
            <option value="workflow">{{ t('difyWorkflow.modeWorkflow') }}</option>
            <option value="advanced-chat">{{ t('difyWorkflow.modeAdvancedChat') }}</option>
          </select>
        </label>
        <div class="modal-actions">
          <button class="btn-ghost" @click="createOpen = false">{{ t('difyWorkflow.cancel') }}</button>
          <button class="btn-primary" :disabled="busy" @click="createWorkflow">{{ t('difyWorkflow.confirmCreate') }}</button>
        </div>
      </div>
    </div>

    <!-- 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：卡片编辑弹框，修改工作流名称、描述与图标而不进入画布；代码来源：AI生成 -->
    <div v-if="metaEditOpen" class="modal-backdrop" @click.self="metaEditOpen = false">
      <div class="modal">
        <div class="modal-title">{{ t('difyWorkflow.editMetaTitle') }}</div>
        <label class="field">
          <span>{{ t('difyWorkflow.nodeTitle') }}</span>
          <input v-model="metaEditForm.name" :placeholder="t('difyWorkflow.namePlaceholder')" />
        </label>
        <label class="field">
          <span>{{ t('difyWorkflow.descPlaceholder') }}</span>
          <textarea v-model="metaEditForm.description" rows="4" />
        </label>
        <div class="field">
          <span>{{ t('difyWorkflow.icon') }}</span>
          <button type="button" class="meta-icon-trigger" @click="iconPickerOpen = true">
            <span class="meta-icon-preview" :style="cardIconStyle(metaEditForm)">
              <SkillIcon v-if="metaEditForm.icon" :value="metaEditForm.icon" :size="20" :fallback="cardInitial(metaEditForm)" />
              <template v-else>{{ cardInitial(metaEditForm) }}</template>
            </span>
            <span class="meta-icon-value">{{ metaEditForm.icon || t('common.iconPicker.none') }}</span>
            <span class="meta-icon-action">{{ t('common.iconPicker.pickerOpen') }}</span>
          </button>
        </div>
        <div class="modal-actions">
          <button class="btn-ghost" @click="metaEditOpen = false">{{ t('difyWorkflow.cancel') }}</button>
          <button class="btn-primary" :disabled="busy" @click="saveMetaEdit">{{ t('difyWorkflow.editMetaSave') }}</button>
        </div>
      </div>
    </div>
    <SkillIconPicker v-model:visible="iconPickerOpen" v-model="metaEditForm.icon" />

    <!-- 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：发布确认弹框，支持填写可选发布说明；代码来源：AI生成 -->
    <div v-if="publishOpen" class="modal-backdrop" @click.self="publishOpen = false">
      <div class="modal">
        <div class="modal-title">{{ t('difyWorkflow.publishTitle') }}</div>
        <div class="publish-hint">{{ t('difyWorkflow.publishConfirm') }}</div>
        <label class="field">
          <span>{{ t('difyWorkflow.publishNotePlaceholder') }}</span>
          <textarea v-model="publishNote" rows="3" :placeholder="t('difyWorkflow.publishNotePlaceholder')" />
        </label>
        <div class="modal-actions">
          <button class="btn-ghost" @click="publishOpen = false">{{ t('difyWorkflow.cancel') }}</button>
          <button class="btn-primary" :disabled="busy" @click="confirmPublish">{{ t('difyWorkflow.publishConfirmText') }}</button>
        </div>
      </div>
    </div>

    <!-- 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批待办弹框：分页列表、日期筛选、产物详情与通过/驳回；代码来源：AI生成 -->
    <div v-if="approvalOpen" class="modal-backdrop" @click.self="approvalOpen = false">
      <div class="modal approval-modal">
        <div class="modal-title">{{ t('difyWorkflow.approvalTitle') }}</div>
        <div class="publish-hint">{{ t('difyWorkflow.approvalHint') }}</div>
        <div class="approval-toolbar">
          <el-date-picker
            v-model="approvalDateRange"
            type="daterange"
            range-separator="–"
            :start-placeholder="t('difyWorkflow.approvalStartDate')"
            :end-placeholder="t('difyWorkflow.approvalEndDate')"
            format="YYYY-MM-DD"
            value-format="YYYY-MM-DD"
            :clearable="false"
            size="small"
            @change="onApprovalDateChange"
          />
          
          <button class="btn-ghost" :disabled="approvalLoading" @click="void loadApprovals()">{{ t('difyWorkflow.refresh') }}</button>
        </div>
        <div class="approval-body">
          <div class="approval-list">
            <div v-if="approvalLoading" class="diag-empty">{{ t('difyWorkflow.approvalLoading') }}</div>
            <div v-else-if="!approvalRows.length" class="diag-empty">{{ t('difyWorkflow.approvalEmpty') }}</div>
            <button
              v-for="row in approvalRows"
              :key="row.pauseId"
              class="approval-row"
              :class="{ 'approval-row--active': approvalSelectedId === row.pauseId }"
              @click="openApprovalDetail(row)"
            >
              <span class="approval-row-title">{{ row.nodeTitle || row.nodeId }}</span>
              <span class="approval-row-meta">{{ row.workflowName || t('difyWorkflow.unnamed') }}</span>
              <span class="approval-row-meta">{{ formatDateTime(row.pausedAt) }} · {{ row.createdBy || 'system' }}</span>
              <span class="approval-row-status" :class="approvalStatusClass(row)">{{ approvalStatusText(row) }}</span>
            </button>
            <div class="approval-pager">
              <McPagination
                v-model:page="approvalPage"
                v-model:size="approvalSize"
                :total="approvalTotal"
                :sizes="[10, 15, 20, 50]"
                @change="void loadApprovals()"
              />
            </div>
          </div>
          <div class="approval-detail">
            <template v-if="approvalDetail">
              <div class="approval-detail-head">
                <div class="approval-detail-title">{{ t('difyWorkflow.approvalDetailTitle') }}</div>
                <div class="approval-detail-sub">
                  {{ t('difyWorkflow.approvalWorkflow') }}: {{ approvalDetail.workflowName || t('difyWorkflow.unnamed') }}
                  · {{ t('difyWorkflow.approvalApprover') }}: {{ approvalDetail.approver || '-' }}
                </div>
              </div>
              <!-- 修改人:祝奔；时间：2026-12-15T06:40:00.000Z；修改原因/内容：待审产物按类型回显：markdown 走对话同款渲染，JSON 走高亮视图，并可切换原文；代码来源：AI生成 -->
              <div class="approval-material-head">
                <span class="approval-material-label">{{ t('difyWorkflow.approvalDetailTitle') }}</span>
                <button class="link-btn" @click="approvalShowRaw = !approvalShowRaw">
                  {{ approvalShowRaw ? t('difyWorkflow.approvalPreview') : t('difyWorkflow.approvalRaw') }}
                </button>
              </div>
              <template v-if="approvalShowRaw">
                <pre class="approval-material approval-material--raw">{{ approvalDetail.materialText || '—' }}</pre>
              </template>
              <template v-else-if="approvalIsJson">
                <div class="approval-material approval-material--rendered">
                  <JsonView :raw="approvalDetail.materialText || ''" />
                </div>
              </template>
              <template v-else>
                <div
                  v-if="approvalMaterialHtml"
                  class="approval-material approval-material--rendered markdown-body compact-markdown"
                  v-html="approvalMaterialHtml"
                />
                <div v-else class="diag-empty">—</div>
              </template>
              <div v-if="approvalDetail.status !== 'PENDING'" class="approval-hint">
                {{ approvalStatusText(approvalDetail) }} · {{ approvalDetail.decidedBy || '' }}
              </div>
              <!-- 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：审批提交后实时展示续跑节点进度与专家输出，避免用户只看到灰色按钮；代码来源：AI生成 -->
              <div v-if="approvalStreaming || approvalProgress.length" class="approval-resume">
                <div class="approval-resume-head">
                  <span>{{ t('difyWorkflow.approvalResumeTitle') }}</span>
                  <span v-if="!approvalStreaming" class="approval-resume-flag">{{ t('difyWorkflow.approvalResumeDone') }}</span>
                </div>
                <div v-if="!approvalProgress.length" class="diag-empty">{{ t('difyWorkflow.approvalResumeEmpty') }}</div>
                <div v-for="node in approvalProgress" :key="node.nodeId" class="approval-resume-row">
                  <span class="approval-resume-dot" :class="detailStatusClass(node.status)">{{ detailStatusText(node.status) }}</span>
                  <span class="approval-resume-name">{{ node.title || node.nodeId }}</span>
                  <span class="approval-resume-type">{{ node.nodeType }}</span>
                  <span class="approval-resume-time">{{ formatDuration(node.elapsedMs) }}</span>
                </div>
                <pre v-if="approvalResumeText" class="approval-resume-text">{{ approvalResumeText }}</pre>
              </div>
              <label class="field">
                <span>{{ t('difyWorkflow.approvalComment') }}</span>
                <textarea v-model="approvalComment" rows="3" :disabled="approvalBusy || approvalDetail.status !== 'PENDING'" />
              </label>
              <div v-if="approvalDetail.status === 'PENDING'" class="modal-actions">
                <button class="btn-ghost" :disabled="approvalBusy" @click="submitApproval('REJECT')">{{ t('difyWorkflow.approvalReject') }}</button>
                <button class="btn-primary" :disabled="approvalBusy" @click="submitApproval('APPROVE')">{{ t('difyWorkflow.approvalApprove') }}</button>
              </div>
            </template>
            <div v-else class="diag-empty">{{ t('difyWorkflow.selectNode') }}</div>
          </div>
        </div>
      </div>
    </div>

    <div v-if="childNodeModalOpen" class="modal-backdrop" @click.self="childNodeModalOpen = false">
      <div class="modal">
        <div class="modal-title">{{ t('difyWorkflow.selectChildNode') }}</div>
        <div class="child-node-list">
          <button v-for="type in addableChildTypes" :key="type" class="child-node-option" @click="confirmAddChildNode(type)">
            <span class="child-node-icon">{{ nodeTypeLabel(type).slice(0, 2) }}</span>
            <span>{{ nodeTypeLabel(type) }}</span>
          </button>
        </div>
        <div class="modal-actions">
          <button class="btn-ghost" @click="childNodeModalOpen = false">{{ t('difyWorkflow.cancel') }}</button>
        </div>
      </div>
    </div>

    <div v-if="importOpen" class="modal-backdrop" @click.self="importOpen = false">
      <div class="modal">
        <div class="modal-title">
          {{ importTarget ? `${t('difyWorkflow.importFileTitle')} · ${importTarget.name}` : t('difyWorkflow.importTitle') }}
        </div>
        <div class="import-file-hint">{{ t('difyWorkflow.importFileHint') }}</div>
        <label class="file-picker">
          <input ref="fileInput" type="file" accept=".yml" @change="onImportFileChange" />
          <span class="btn-ghost">{{ t('difyWorkflow.chooseFile') }}</span>
        </label>
        <div v-if="importFileName" class="file-name">{{ importFileName }}</div>
        <div class="modal-actions">
          <button class="btn-ghost" @click="importOpen = false">{{ t('difyWorkflow.cancel') }}</button>
          <button class="btn-primary" :disabled="busy || !importYaml.trim()" @click="confirmImport">
            {{ t('difyWorkflow.confirmImport') }}
          </button>
        </div>
      </div>
    </div>

    <div v-if="variableModalOpen" class="modal-backdrop" @click.self="variableModalOpen = false">
      <div class="modal">
        <div class="modal-title">
          {{ editingVariableIndex === null ? t('difyWorkflow.addVariable') : t('difyWorkflow.editVariable') }}
        </div>
        <label class="field">
          <span>{{ t('difyWorkflow.variableLabel') }}</span>
          <input v-model="variableForm.label" />
        </label>
        <label class="field">
          <span>{{ t('difyWorkflow.variableName') }}</span>
          <input v-model="variableForm.variable" :placeholder="t('difyWorkflow.variableNamePlaceholder')" />
        </label>
        <label class="field">
          <span>{{ t('difyWorkflow.variableType') }}</span>
          <select v-model="variableForm.type">
            <option value="string">{{ t('difyWorkflow.variableString') }}</option>
            <option value="number">{{ t('difyWorkflow.variableNumber') }}</option>
            <!-- 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：开始节点新增变量支持 file 类型，允许上传文件；代码来源：AI生成 -->
            <option value="file">{{ t('difyWorkflow.variableFile') }}</option>
          </select>
        </label>
        <label class="check-field">
          <input v-model="variableForm.required" type="checkbox" />
          {{ t('difyWorkflow.variableRequired') }}
        </label>
        <div class="modal-actions">
          <button class="btn-ghost" @click="variableModalOpen = false">{{ t('difyWorkflow.cancel') }}</button>
          <button class="btn-primary" @click="saveVariable">{{ t('difyWorkflow.saveVariable') }}</button>
        </div>
      </div>
    </div>

    <!-- 修改人:祝奔；时间：2026-12-14T09:32:41.000Z；修改原因/内容：版本历史抽屉改为非模态悬浮，不遮挡画布与节点属性面板；代码来源：AI生成 -->
    <!-- 修改人:祝奔；时间：2026-12-24T07:00:06.403Z；修改原因/内容：保存调试与运行记录抽屉改为右侧非模态悬浮，不影响画布操作流程；代码来源：AI生成 -->
    <div
      v-if="debugOpen"
      class="debug-backdrop"
      :class="{
        'debug-backdrop--floating': drawerMode === 'versions',
        'debug-backdrop--side': drawerMode !== 'versions',
      }"
      @click.self="debugOpen = false"
    >
      <aside class="debug-drawer" @click.stop>
        <div class="debug-header">
          <div class="debug-header-main">
            <!-- 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：调试抽屉支持在对话与运行详情间切换；代码来源：AI生成 -->
            <!-- 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：详情返回按钮按来源回到调试或运行记录列表；代码来源：AI生成 -->
            <button v-if="drawerMode === 'detail'" class="debug-back-btn" :title="detailReturnMode === 'history' ? t('difyWorkflow.backToHistory') : t('difyWorkflow.backToDebug')" @click="drawerMode = detailReturnMode">←</button>
            <div>
              <div class="debug-title">{{ drawerMode === 'detail' ? t('difyWorkflow.runDetailTitle') : drawerMode === 'history' ? t('difyWorkflow.runHistoryTitle') : drawerMode === 'versions' ? t('difyWorkflow.versionHistory') : t('difyWorkflow.debugTitle') }}</div>
              <div class="debug-hint">{{ drawerMode === 'detail' ? t('difyWorkflow.runDetailHint') : drawerMode === 'history' ? t('difyWorkflow.runHistoryHint') : drawerMode === 'versions' ? t('difyWorkflow.versionHistoryHint') : t('difyWorkflow.debugHint') }}</div>
            </div>
          </div>
          <button class="btn-ghost" @click="closeDebugDrawer()">✕</button>
        </div>
        <template v-if="drawerMode === 'chat'">
          <div class="debug-chat">
            <div v-for="(message, i) in debugMessages" :key="i" class="debug-message" :class="message.role">
              <div class="debug-role">{{ message.role === 'user' ? 'User' : 'Assistant' }}</div>
              <!-- 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：流式思考过程单独展示，正文逐块追加；代码来源：AI生成 -->
              <pre v-if="message.thinking" class="debug-thinking">{{ message.thinking }}</pre>
              <pre>{{ message.content }}</pre>
              <!-- 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：结果下方展示总耗时与详情入口；代码来源：AI生成 -->
              <div v-if="message.meta" class="debug-message-meta">
                <span>{{ t('difyWorkflow.totalElapsed') }}: {{ formatDuration(message.meta.elapsedMs) }}</span>
                <button class="debug-detail-btn" :title="t('difyWorkflow.runDetails')" @click="openRunDetails(message.meta)">
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                </button>
              </div>
            </div>
            <div v-if="debugRunning" class="debug-message assistant">
              <div class="debug-role">Assistant</div>
              <pre>{{ t('difyWorkflow.debugRunning') }}</pre>
            </div>
          </div>
          <div class="debug-form">
            <div v-if="!debugVariables.length" class="diag-empty">{{ t('difyWorkflow.debugNoVariables') }}</div>
            <!-- 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：file 类型开始变量提供上传入口，上传后将服务端绝对路径写入调试输入供下游使用；代码来源：AI生成 -->
            <template v-for="v in debugVariables" :key="String(v.variable)">
              <div v-if="v.type === 'file'" class="field debug-file-field">
                <span>{{ v.label || v.variable }}</span>
                <div class="debug-file-picker">
                  <label class="btn-ghost debug-file-btn">
                    {{ debugFileUploading[String(v.variable)] ? t('difyWorkflow.debugFileUploading') : t('difyWorkflow.debugFileSelect') }}
                    <input
                      type="file"
                      :disabled="debugFileUploading[String(v.variable)]"
                      @change="onDebugFileChange(String(v.variable), $event)"
                    />
                  </label>
                  <button
                    v-if="debugInputs[String(v.variable)]"
                    class="link-btn"
                    @click="clearDebugFile(String(v.variable))"
                  >{{ t('difyWorkflow.debugFileClear') }}</button>
                </div>
                <div v-if="debugInputs[String(v.variable)]" class="debug-file-meta">
                  <span v-if="debugFileNames[String(v.variable)]" class="debug-file-name">{{ debugFileNames[String(v.variable)] }}</span>
                  <code class="debug-file-path" :title="String(debugInputs[String(v.variable)])">{{ debugInputs[String(v.variable)] }}</code>
                </div>
              </div>
              <label v-else class="field">
                <span>{{ v.label || v.variable }}</span>
                <textarea
                  v-if="v.type !== 'number'"
                  v-model="debugInputs[String(v.variable)]"
                  :placeholder="String(v.variable)"
                  :autosize="true"
                />
                <input
                  v-else
                  v-model.number="debugInputs[String(v.variable)]"
                  type="number"
                  :placeholder="String(v.variable)"
                />
              </label>
            </template>
            <div class="debug-actions">
              <button class="btn-ghost" @click="debugOpen = false">{{ t('difyWorkflow.cancel') }}</button>
              <!-- 修改人:祝奔；时间：2026-12-15T00:55:27.000Z；修改原因/内容：调试运行中把发送切换为停止，按 runId 请求中止；代码来源：AI生成 -->
              <button v-if="debugRunning" class="btn-danger" :disabled="debugStopping" @click="stopDebug">
                {{ debugStopping ? t('difyWorkflow.debugStopping') : t('difyWorkflow.debugStop') }}
              </button>
              <button v-else class="btn-primary" :disabled="debugFileUploadingActive" @click="sendDebug">{{ t('difyWorkflow.debugSend') }}</button>
            </div>
          </div>
        </template>

        <!-- 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：运行记录列表，展示调用人、时间、耗时、状态与调试模式；代码来源：AI生成 -->
        <template v-else-if="drawerMode === 'history'">
          <!-- 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：运行记录工具栏增加日期范围查询，默认近7天；代码来源：AI生成 -->
          <div class="history-toolbar">
            <div class="history-filters">
              <button
                v-for="opt in historyFilterOptions"
                :key="opt.value"
                class="history-filter"
                :class="{ active: historyFilter === opt.value }"
                @click="changeHistoryFilter(opt.value)"
              >{{ opt.label }}</button>
            </div>
            <div class="history-range">
              <el-date-picker
                v-model="historyDateRange"
                type="daterange"
                range-separator="–"
                :start-placeholder="t('difyWorkflow.historyStartDate')"
                :end-placeholder="t('difyWorkflow.historyEndDate')"
                format="YYYY-MM-DD"
                value-format="YYYY-MM-DD"
                :clearable="false"
                size="small"
                @change="onHistoryDateChange()"
              />
              <button class="btn-ghost" :disabled="historyLoading" @click="void loadHistoryRuns()">{{ t('difyWorkflow.refresh') }}</button>
            </div>
          </div>
          <div class="history-list">
            <div v-if="historyLoading" class="diag-empty">{{ t('difyWorkflow.historyLoading') }}</div>
            <div v-else-if="!historyRuns.length" class="diag-empty">{{ t('difyWorkflow.historyEmpty') }}</div>
            <!-- 修改人:祝奔；时间：2026-12-14T09:04:19.000Z；修改原因/内容：已查看的运行记录行高亮，运行时间改为完整年月日时分秒；代码来源：AI生成 -->
            <button
              v-for="run in historyRuns"
              :key="run.runId"
              class="history-row"
              :class="{ 'history-row--viewed': run.runId === viewedRunId }"
              @click="openHistoryRunDetail(run.runId)"
            >
              <span class="history-row-main">
                <span class="history-run-id">#{{ run.runId }}</span>
                <span class="history-caller">{{ run.createdBy || 'system' }}</span>
                <span class="history-time" :title="formatDateTime(run.startedAt)">{{ formatDateTime(run.startedAt) }}</span>
              </span>
              <span class="history-row-meta">
                <span class="history-elapsed">{{ formatDuration(run.elapsedMs) }}</span>
                <!-- 修改人:祝奔；时间：2026-12-15T04:30:00.000Z；修改原因/内容：待审批运行展示"待 xxx 审批"而非失败；代码来源：AI生成 -->
                <span class="history-status" :class="runStatusClass(run.state)">
                  {{ runStatusText(run) }}
                </span>
                <span class="history-mode" :class="{ 'history-mode--debug': run.runType === 'DEBUG' }">
                  {{ run.runType === 'DEBUG' ? t('difyWorkflow.historyDebug') : t('difyWorkflow.historyPublished') }}
                </span>
              </span>
            </button>
          </div>
          <!-- 修改人:祝奔；时间：2026-12-14T09:08:39.000Z；修改原因/内容：运行记录列表分页，默认 15 条/页，可自定义至 100 条/页；代码来源：AI生成 -->
          <div class="history-pager">
            <McPagination
              v-model:page="historyPage"
              v-model:size="historySize"
              :total="historyTotal"
              :sizes="[15, 20, 30, 50, 100]"
              @change="void loadHistoryRuns()"
            />
          </div>
        </template>

        <!-- 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：版本历史抽屉，倒序分页展示发布版本并支持查看/应用/导出；代码来源：AI生成 -->
        <template v-else-if="drawerMode === 'versions'">
          <div class="version-toolbar">
            <span class="version-hint">{{ viewingRevision ? t('difyWorkflow.versionViewing', { v: `v${viewingRevision.revision}` }) : t('difyWorkflow.versionHistoryHint') }}</span>
            <button v-if="viewingRevision" class="btn-ghost" @click="backToDraft()">{{ t('difyWorkflow.versionBackToDraft') }}</button>
          </div>
          <div class="version-list">
            <div v-if="revisionLoading" class="diag-empty">{{ t('difyWorkflow.historyLoading') }}</div>
            <div v-else-if="!revisionRows.length" class="diag-empty">{{ t('difyWorkflow.versionEmpty') }}</div>
            <div
              v-for="row in revisionRows"
              :key="row.revisionId"
              class="version-row"
              :class="{ 'version-row--viewing': viewingRevision?.revisionId === row.revisionId }"
              @click="viewRevision(row)"
            >
              <div class="version-row-main">
                <span class="version-tag">v{{ row.revision }}</span>
                <span v-if="row.current" class="version-current">{{ t('difyWorkflow.versionCurrent') }}</span>
                <span class="version-time" :title="formatDateTime(row.publishTime)">{{ formatDateTime(row.publishTime) }}</span>
              </div>
              <div class="version-row-sub">
                <span class="version-publisher">{{ row.publishedBy ? `#${row.publishedBy}` : 'system' }}</span>
                <span v-if="row.publishedNote" class="version-note" :title="row.publishedNote">{{ row.publishedNote }}</span>
              </div>
              <div class="version-more" @click.stop>
                <button class="version-more-btn" :aria-label="t('difyWorkflow.moreActions')" @click.stop="toggleRevisionMenu(row.revisionId)">⋯</button>
                <div v-if="revisionMenuId === row.revisionId" class="version-menu" @click.stop>
                  <button @click.stop="applyRevision(row)">{{ t('difyWorkflow.versionApply') }}</button>
                  <button @click.stop="exportRevisionDsl(row)">{{ t('difyWorkflow.versionExportDsl') }}</button>
                </div>
              </div>
            </div>
          </div>
          <div class="version-pager">
            <McPagination
              v-model:page="revisionPage"
              v-model:size="revisionSize"
              :total="revisionTotal"
              :sizes="[10, 20, 50, 100]"
              @change="void loadRevisions()"
            />
          </div>
        </template>

        <!-- 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：运行详情视图，逐节点展示入参、出参、耗时与错误原因；代码来源：AI生成 -->
        <div v-else-if="drawerMode === 'detail'" class="debug-detail">
          <div v-if="!detailData" class="diag-empty">{{ t('difyWorkflow.noRunDetails') }}</div>
          <template v-else>
            <div class="detail-summary">
              <!-- 修改人:祝奔；时间：2026-12-15T04:30:00.000Z；修改原因/内容：运行详情状态文案与列表保持一致；代码来源：AI生成 -->
              <div><span>{{ t('difyWorkflow.runState') }}</span><b :class="runStatusClass(detailData.state)">{{ runStatusText(detailData) }}</b></div>
              <div><span>{{ t('difyWorkflow.totalElapsed') }}</span><b>{{ formatDuration(detailData.elapsedMs) }}</b></div>
              <div v-if="detailData.failedNodeId">
                <span>{{ t('difyWorkflow.failedNode') }}</span>
                <b class="error">{{ nodeTitle(detailData.failedNodeId) }}</b>
              </div>
            </div>
            <div v-if="!detailData.executions.length" class="diag-empty">{{ t('difyWorkflow.noNodeExecutions') }}</div>
            <!-- 修改人:祝奔；时间：2026-12-14T06:52:32.330Z；修改原因/内容：运行详情按迭代节点分组展示每次迭代的子节点执行情况；代码来源：AI生成 -->
            <template v-for="row in detailRows" :key="row.key">
              <!-- 修改人:祝奔；时间：2026-12-14T07:10:05.098Z；修改原因/内容：轮次行与子节点行按展开状态显隐，修复迭代节点点击无法收起；代码来源：AI生成 -->
              <div
                v-if="!row.hidden && row.kind !== 'round'"
                class="detail-node"
                :class="{
                  'detail-node--error': isFailedStatus(row.exec?.status),
                  'detail-node--iteration': row.kind === 'iteration',
                  'detail-node--child': row.kind === 'child',
                }"
                :style="row.depth ? { marginLeft: `${row.depth * 12}px` } : undefined"
              >
                <button class="detail-node-head" @click="toggleDetailRow(row)">
                  <span class="detail-status" :class="detailStatusClass(String(row.exec?.status ?? ''))">{{ detailStatusText(String(row.exec?.status ?? '')) }}</span>
                  <span class="detail-node-name">{{ detailRowTitle(row) }}</span>
                  <span class="detail-node-type">{{ row.exec?.nodeType }}</span>
                  <span class="detail-node-time">{{ formatDuration(row.exec?.elapsedMs) }}</span>
                  <span class="detail-chevron">{{ isRowExpanded(row) ? '▾' : '▸' }}</span>
                </button>
                <div v-if="row.kind !== 'iteration' && isRowExpanded(row)" class="detail-node-body">
                  <div v-if="row.kind === 'child'" class="detail-section">
                    <span class="detail-label">{{ t('difyWorkflow.iteration') }}</span>
                    <span>#{{ Number(row.exec?.iterationIndex ?? 0) + 1 }}</span>
                  </div>
                  <div class="detail-section">
                    <span class="detail-label">{{ t('difyWorkflow.nodeInputs') }}</span>
                    <pre>{{ formatInputTraceJson(row.exec?.inputJson) }}</pre>
                  </div>
                  <!-- 修改人:祝奔；时间：2026-12-24T06:32:42.085Z；修改原因/内容：运行详情展示 LLM 节点渲染后的系统/用户提示词；代码来源：AI生成 -->
                  <div
                    v-for="prompt in promptSectionsOf(row.exec?.inputJson)"
                    :key="prompt.role"
                    class="detail-section"
                  >
                    <span class="detail-label">{{ prompt.label }}</span>
                    <pre>{{ prompt.text }}</pre>
                  </div>
                  <div class="detail-section">
                    <span class="detail-label">{{ t('difyWorkflow.nodeOutputs') }}</span>
                    <pre>{{ formatTraceJson(row.exec?.outputJson) }}</pre>
                  </div>
                  <div v-if="row.exec?.errorMessage" class="detail-section detail-section--error">
                    <span class="detail-label">{{ t('difyWorkflow.nodeError') }}</span>
                    <pre>{{ row.exec.errorMessage }}</pre>
                  </div>
                </div>
              </div>
              <div
                v-else-if="!row.hidden"
                class="detail-round"
                :class="{ 'detail-round--error': isFailedStatus(row.status) }"
                :style="{ marginLeft: `${row.depth * 12}px` }"
              >
                <button class="detail-round-head" @click="toggleDetailRound(String(row.iterationNodeId ?? ''), Number(row.index ?? 0))">
                  <span class="detail-status" :class="detailStatusClass(String(row.status ?? ''))">{{ detailStatusText(String(row.status ?? '')) }}</span>
                  <span class="detail-round-name">{{ t('difyWorkflow.iterationRound', { n: Number(row.index ?? 0) + 1 }) }}</span>
                  <span class="detail-node-time">{{ formatDuration(row.elapsedMs) }}</span>
                  <span class="detail-round-count">{{ t('difyWorkflow.iterationChildCount', { count: row.children?.length ?? 0 }) }}</span>
                  <span class="detail-chevron">{{ expandedRounds.has(`${row.iterationNodeId}#${row.index}`) ? '▾' : '▸' }}</span>
                </button>
                <div
                  v-if="!row.children?.length && expandedRounds.has(`${row.iterationNodeId}#${row.index}`)"
                  class="diag-empty detail-round-empty"
                >
                  {{ t('difyWorkflow.iterationNoChildren') }}
                </div>
              </div>
            </template>
          </template>
        </div>
      </aside>
    </div>

    <div v-if="toast" class="toast">{{ toast }}</div>
  </div>
</template>

<script setup lang="ts">
import { computed, markRaw, nextTick, onMounted, provide, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { Position, VueFlow, type Connection, type Node } from '@vue-flow/core'
import { Background } from '@vue-flow/background'
import { Controls } from '@vue-flow/controls'
import '@vue-flow/core/dist/style.css'
import '@vue-flow/core/dist/theme-default.css'
import '@vue-flow/controls/dist/style.css'
import DifyNode from '@/components/dify/DifyNode.vue'
import { mcConfirm } from '@/components/common/useConfirm'
import McPagination from '@/components/common/McPagination.vue'
// 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：复用通用图标组件与图标选择器，支持编辑工作流图标；代码来源：AI生成
import SkillIcon from '@/components/common/SkillIcon.vue'
import SkillIconPicker from '@/components/common/SkillIconPicker.vue'
// 修改人:祝奔；时间：2026-12-15T06:40:00.000Z；修改原因/内容：复用对话同款 markdown 渲染与 JSON 视图展示待审产物；代码来源：AI生成
import JsonView from '@/components/chat/JsonView.vue'
import { useMarkdownRenderer } from '@/composables/useMarkdownRenderer'
import { kbAccent, kbAccentFg, kbInitial, relativeTime } from '@/views/Wiki/utils/kbVisual'
import {
  addIterationChildToGraph,
  addNodeToGraph,
  buildGraph,
  connectNodes,
  copyNodeInGraph,
  deleteEdgeFromGraph,
  deleteNodeFromGraph,
  difyNodeAddChildKey,
  difyNodeResizeKey,
  graphToJson,
  listVariableOptions,
  nodeOutputKeys,
  type DifyNodeData,
  type VariableOption,
} from '@/composables/useDifyGraph'
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：调试抽屉改为事件驱动的流式渲染，引入 useStream 实例类型；代码来源：AI生成
import type { UseStreamReturn } from '@/composables/chat/useStream'
import {
  agentApi,
  createDifyDebugStream,
  // 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：审批决策走 SSE 流，引入工厂函数；代码来源：AI生成
  createDifyApprovalDecideStream,
  difyWorkflowApi,
  mcpApi,
  modelApi,
  wikiApi,
  // 修改人:祝奔；时间：2026-12-15T04:05:00.000Z；修改原因/内容：引入工作区成员 API 供审批人下拉使用；代码来源：AI生成
  workspaceTeamApi,
  // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：引入人工审批 DTO 类型；代码来源：AI生成
  type DifyApprovalSummary,
  type DifyApprovalDetail,
  type McpToolDescriptor,
  type DifyCompileResult,
  type DifyImportDiagnostic,
  type DifyNodeExecution,
  type DifyPublishedWorkflow,
  type DifyWorkflowRevisionSummary,
  type DifyWorkflowRunSummary,
  type DifyWorkflowSummary,
} from '@/api'

const { t, locale } = useI18n()

type ViewMode = 'list' | 'editor'

const view = ref<ViewMode>('list')
const searchInput = ref('')
const page = ref(1)
const size = ref(10)
const workflows = ref<DifyWorkflowSummary[]>([])
const selectedId = ref<number | null>(null)
const selected = ref<DifyWorkflowSummary | null>(null)
const draftJson = ref('')
const nodes = ref<any[]>([])
const edges = ref<any[]>([])
const selectedNodeId = ref<string | null>(null)
const diagnostics = ref<DifyImportDiagnostic[]>([])
const busy = ref(false)
const toast = ref('')
const openMenuId = ref<number | null>(null)
const flowRef = ref<any>(null)
const canvasMenu = ref<{
  kind: 'add' | 'edge' | 'node'
  x: number
  y: number
  edgeId?: string
  nodeId?: string
  position?: { x: number; y: number }
} | null>(null)
const createOpen = ref(false)
const newWorkflow = ref({ name: '', description: '', mode: 'workflow' })
// 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：卡片元数据编辑弹框与图标选择器状态；代码来源：AI生成
const metaEditOpen = ref(false)
const iconPickerOpen = ref(false)
const metaEditForm = ref<{ id: number; name: string; description: string; icon: string }>({
  id: 0, name: '', description: '', icon: '',
})
const importOpen = ref(false)
const importTarget = ref<DifyWorkflowSummary | null>(null)
const importFileName = ref('')
const importYaml = ref('')
const fileInput = ref<HTMLInputElement | null>(null)
const selectedNodeTitle = ref('')
const variableModalOpen = ref(false)
const editingVariableIndex = ref<number | null>(null)
const variableForm = ref({ label: '', variable: '', type: 'string', required: true })
const selectorMenuIndex = ref<number | null>(null)
const selectorField = ref<NodeField | null>(null)
const selectorSearch = ref('')
const promptMenuIndex = ref<number | null>(null)
const promptSearch = ref('')
// 修改人:祝奔；时间：2026-12-18T00:00:00.000Z；修改原因/内容：记录 LLM 提示词文本框光标位置，变量插入到光标处而非末尾；代码来源：AI生成
interface PromptCursorState {
  index: number
  start: number
  end: number
  el: HTMLTextAreaElement
}
let promptCursor: PromptCursorState | null = null

function rememberPromptCursor(index: number, event: Event) {
  const el = event.target as HTMLTextAreaElement
  promptCursor = { index, start: el.selectionStart ?? el.value.length, end: el.selectionEnd ?? el.value.length, el }
}
const answerVarMenuOpen = ref(false)
const answerVarSearch = ref('')
const pickField = ref<NodeField | null>(null)
const pickMenuOpen = ref(false)
const pickSearch = ref('')
const conditionMenu = ref<{ kind: 'left' | 'value'; caseIndex: number; condIndex: number } | null>(null)
const conditionSearch = ref('')
const variableTargetNodeId = ref<string | null>(null)
// 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：增加发布弹框状态与已发布快照缓存；代码来源：AI生成
const publishOpen = ref(false)
const publishNote = ref('')
const publishedInfo = ref<DifyPublishedWorkflow | null>(null)
const debugOpen = ref(false)
const debugRunning = ref(false)
// 修改人:祝奔；时间：2026-12-15T00:55:27.000Z；修改原因/内容：保存 stream_started 返回的 runId 供停止按钮调用 stopRun，并用 stopping 防止重复点击；代码来源：AI生成
const debugRunId = ref('')
const debugStopping = ref(false)
// 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：增加运行详情状态、耗时展示与画布标记状态；代码来源：AI生成
interface DebugMessageMeta {
  runId: string
  state: string
  elapsedMs?: number | null
  failedNodeId?: string | null
  executions: DifyNodeExecution[]
}
const debugInputs = ref<Record<string, any>>({})
// 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：调试抽屉 file 类型变量上传状态、文件名与上传中标记；代码来源：AI生成
const debugFileNames = ref<Record<string, string>>({})
const debugFileUploading = ref<Record<string, boolean>>({})
const debugFileUploadingActive = computed(() => Object.values(debugFileUploading.value).some(Boolean))
// 修改人:祝奔；时间：2026-12-17T04:59:18.895Z；修改原因/内容：按工作流缓存调试录入参数，便于修改节点后再次调试时复用上次输入；代码来源：AI生成
const debugInputsByWorkflow = ref<Record<string, Record<string, any>>>({})
// 修改人:祝奔；时间：2026-12-17T04:59:18.895Z；修改原因/内容：调试参数变化时实时按工作流缓存，无论是否发送均保留用户录入值；代码来源：AI生成
watch(debugInputs, (value) => {
  if (!selected.value) return
  debugInputsByWorkflow.value[String(selected.value.id)] = { ...value }
}, { deep: true })
// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：消息支持流式思考过程，并保留当前 SSE 连接以便抽屉关闭时断开；代码来源：AI生成
interface DebugMessage {
  role: 'user' | 'assistant'
  content: string
  thinking?: string
  meta?: DebugMessageMeta
}
const debugMessages = ref<DebugMessage[]>([])
let debugStream: UseStreamReturn | null = null
let debugUnsubscribers: Array<() => void> = []
// 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：抽屉增加版本历史模式；代码来源：AI生成
const drawerMode = ref<'chat' | 'history' | 'detail' | 'versions'>('chat')
// 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：增加运行记录抽屉状态与详情返回来源；代码来源：AI生成
const detailReturnMode = ref<'chat' | 'history'>('chat')
// 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：版本历史列表分页、查看与操作状态；代码来源：AI生成
const revisionRows = ref<DifyWorkflowRevisionSummary[]>([])
const revisionPage = ref(1)
const revisionSize = ref(10)
const revisionTotal = ref(0)
const revisionLoading = ref(false)
const revisionMenuId = ref<number | null>(null)
const viewingRevision = ref<(DifyWorkflowRevisionSummary & { graphJson: string }) | null>(null)
const historyWorkflow = ref<DifyWorkflowSummary | null>(null)
const historyRuns = ref<DifyWorkflowRunSummary[]>([])
// 修改人:祝奔；时间：2026-12-14T09:08:39.000Z；修改原因/内容：运行记录分页状态，默认每页 15 条、最多 100 条；代码来源：AI生成
const historyPage = ref(1)
const historySize = ref(15)
const historyTotal = ref(0)
// 修改人:祝奔；时间：2026-12-14T09:04:19.000Z；修改原因/内容：记录最近查看的运行记录，返回列表后保持高亮；代码来源：AI生成
const viewedRunId = ref<string | null>(null)
const historyFilter = ref<'ALL' | 'DEBUG' | 'PUBLISHED'>('ALL')
// 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：运行记录默认查询近7天（今天往前6天至今天）；代码来源：AI生成
function defaultHistoryDateRange(): [string, string] {
  const end = new Date()
  const start = new Date(end)
  start.setDate(start.getDate() - 6)
  const format = (value: Date) => `${value.getFullYear()}-${String(value.getMonth() + 1).padStart(2, '0')}-${String(value.getDate()).padStart(2, '0')}`
  return [format(start), format(end)]
}
const historyDateRange = ref<[string, string]>(defaultHistoryDateRange())
const historyLoading = ref(false)
const detailData = ref<DebugMessageMeta | null>(null)
// 修改人:祝奔；时间：2026-12-16T01:46:21.352Z；修改原因/内容：运行详情查看态缓存画布，进入详情时渲染本次执行的节点流程，返回时还原草稿画布；代码来源：AI生成
interface DetailCanvasBackup {
  nodes: any[]
  edges: any[]
  selectedNodeId: string | null
  hasRunTrace: boolean
}
const detailCanvasBackup = ref<DetailCanvasBackup | null>(null)
const canvasReadonly = computed(() => Boolean(viewingRevision.value) || drawerMode.value === 'detail')
const expandedDetailNodes = ref<Set<string>>(new Set())
// 修改人:祝奔；时间：2026-12-14T06:52:32.330Z；修改原因/内容：增加迭代容器与轮次的展开状态，供运行详情分组展示；代码来源：AI生成
const expandedIterations = ref<Set<string>>(new Set())
const expandedRounds = ref<Set<string>>(new Set())
const hasRunTrace = ref(false)
const modelOptions = ref<Array<{ provider: string; modelName: string; label: string; value: string }>>([])
const expertOptions = ref<Array<{ id: string | number; name: string; description?: string }>>([])
// 修改人:祝奔；时间：2026-12-15T04:05:00.000Z；修改原因/内容：工作区成员列表，供人工审批节点审批人单选；代码来源：AI生成
interface ApproverOption { userId: string | number; username: string; nickname: string; role: string }
const approverOptions = ref<ApproverOption[]>([])
// 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：加载当前项目知识库列表供知识检索节点单选；代码来源：AI生成
const kbOptions = ref<Array<{ id: string | number; name: string }>>([])
// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：新增 MCP 连接/工具/入参级联配置状态；代码来源：AI生成
interface McpServerOption { id: string | number; name: string }
interface McpArgRow {
  name: string
  type: string
  required: boolean
  description: string
  value_type: 'constant' | 'variable'
  value: any
  value_selector: string[]
  enum?: any[]
}
const mcpServerOptions = ref<McpServerOption[]>([])
const mcpToolOptions = ref<McpToolDescriptor[]>([])
const mcpArgRows = ref<McpArgRow[]>([])
const mcpArgMenuIndex = ref<number | null>(null)
const mcpArgSearch = ref('')
const childNodeTarget = ref<{ iterationId: string; startNodeId: string } | null>(null)
const childNodeModalOpen = ref(false)

// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批弹框状态、默认近 7 天日期范围与分页；代码来源：AI生成
function defaultApprovalDateRange(): [string, string] {
  const end = new Date()
  const start = new Date(end)
  start.setDate(start.getDate() - 6)
  const fmt = (v: Date) => `${v.getFullYear()}-${String(v.getMonth() + 1).padStart(2, '0')}-${String(v.getDate()).padStart(2, '0')}`
  return [fmt(start), fmt(end)]
}
const approvalOpen = ref(false)
const approvalLoading = ref(false)
const approvalBusy = ref(false)
const approvalRows = ref<DifyApprovalSummary[]>([])
// 修改人:祝奔；时间：2026-12-16T02:12:15.564Z；修改原因/内容：按工作流聚合当前登录人的待审批数，供卡片列表冒泡提醒；代码来源：AI生成
const pendingApprovalCounts = ref<Record<string, number>>({})
const approvalTotal = ref(0)
const approvalPage = ref(1)
const approvalSize = ref(15)
const approvalDateRange = ref<[string, string]>(defaultApprovalDateRange())
// 修改人:祝奔；时间：2026-12-25T10:30:39.041Z；修改原因/内容：审批弹框支持按流程 id 过滤（空表示查全部工作流）；代码来源：AI生成
const approvalWorkflowId = ref<number | null>(null)
const approvalWorkflowName = ref('')
const approvalSelectedId = ref<string | null>(null)
const approvalDetail = ref<DifyApprovalDetail | null>(null)
const approvalComment = ref('')
// 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：审批决策 SSE 进度状态：节点执行进度、专家正文增量与流转中标记；代码来源：AI生成
interface ApprovalProgressNode {
  nodeId: string
  nodeType: string
  title: string
  status: string
  elapsedMs?: number | null
  errorMessage?: string | null
}
const approvalProgress = ref<ApprovalProgressNode[]>([])
const approvalResumeText = ref('')
const approvalStreaming = ref(false)
let approvalStream: UseStreamReturn | null = null
let approvalUnsubscribers: Array<() => void> = []
// 修改人:祝奔；时间：2026-12-15T06:40:00.000Z；修改原因/内容：待审产物渲染状态：markdown/JSON 分流、原文预览切换；代码来源：AI生成
const { renderMarkdown } = useMarkdownRenderer()
const approvalShowRaw = ref(false)
const approvalIsJson = computed(() => String(approvalDetail.value?.materialKind ?? '').toLowerCase() === 'json')
const approvalMaterialHtml = computed(() =>
  approvalDetail.value && !approvalIsJson.value
    ? renderMarkdown(approvalDetail.value.materialText ?? '', { wikilink: 'none' })
    : '')

// 自定义节点缩放：拖动中只改画布尺寸，松手后同步草稿，避免频繁重建图导致手柄丢失。
provide(difyNodeResizeKey, ({ id, width, height, persist }) => {
  // 修改人:祝奔；时间：2026-12-16T01:46:21.352Z；修改原因/内容：运行详情临时画布禁止缩放写回草稿；代码来源：AI生成
  if (canvasReadonly.value) return
  const node = nodes.value.find((n) => String(n.id) === String(id))
  if (!node) return
  const style = (node.style && typeof node.style === 'object' && !Array.isArray(node.style))
    ? node.style as Record<string, any>
    : {}
  style.width = `${width}px`
  style.height = `${height}px`
  node.style = style
  // 同步 VueFlow 内部节点，保证缩放过程中连线锚点跟随，而不必重建整张图。
  flowRef.value?.updateNode?.(String(id), { style: { ...style } })
  if (node.data?.raw) {
    node.data.raw.width = width
    node.data.raw.height = height
  }
  if (persist) draftJson.value = graphToJson(nodes.value, edges.value, draftJson.value)
})

provide(difyNodeAddChildKey, ({ iterationId, startNodeId }) => {
  if (canvasReadonly.value) return
  childNodeTarget.value = { iterationId, startNodeId }
  childNodeModalOpen.value = true
})

const nodeTypes = { dify: markRaw(DifyNode) }
const defaultEdgeOptions = { type: 'default' as const, style: { stroke: 'var(--mc-border)', strokeWidth: 2 } }
//去掉'template-transform'节点
// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：画布新增 MCP 节点入口；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：画布新增人工审批节点入口；代码来源：AI生成
const addableTypes = ['start', 'end', 'answer', 'llm', 'agent', 'if-else', 'code', 'http-request', 'iteration', 'knowledge-retrieval', 'mcp', 'human']
// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：迭代子节点禁止放置人工审批，避免断点无法冒泡；代码来源：AI生成
const addableChildTypes = addableTypes.filter((type) => type !== 'start' && type !== 'iteration' && type !== 'human')

const selectedNode = computed<any | null>(
  () => nodes.value.find((n) => n.id === selectedNodeId.value) ?? null)

// 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：根据发布标记计算编辑器状态徽标文案；代码来源：AI生成
const isDirty = computed(() => Boolean(selected.value?.dirty))
const publishBadgeText = computed(() => {
  if (!selected.value?.latestRevisionId) return t('difyWorkflow.draftBadge')
  if (isDirty.value) return t('difyWorkflow.dirtyBadge')
  return publishedInfo.value
    ? `${t('difyWorkflow.publishedBadge')} v${publishedInfo.value.revision}`
    : t('difyWorkflow.publishedBadge')
})

interface VariableGroup {
  key: string
  label: string
  options: VariableOption[]
}

const groupedVariables = computed<VariableGroup[]>(() => {
  const groups = new Map<string, VariableGroup>()
  const labels: Record<string, string> = {
    upstream: t('difyWorkflow.upstream'),
    system: t('difyWorkflow.system'),
    environment: t('difyWorkflow.environment'),
    conversation: t('difyWorkflow.conversation'),
  }
  // 修改人:祝奔；时间：2026-12-14T09:32:41.000Z；修改原因/内容：历史版本查看时变量列表取自该版本图，保持与节点属性一致；代码来源：AI生成
  listVariableOptions(viewingRevision.value?.graphJson ?? draftJson.value, selectedNodeId.value ?? undefined).forEach((opt) => {
    if (!groups.has(opt.group)) groups.set(opt.group, { key: opt.group, label: labels[opt.group] ?? opt.group, options: [] })
    groups.get(opt.group)!.options.push(opt)
  })
  return Array.from(groups.values())
})

const startVariables = computed<Array<Record<string, any>>>(() => {
  const raw = selectedNode.value?.data?.raw?.data
  return Array.isArray(raw?.variables) ? raw.variables : []
})

// 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：字段定义增加知识库单选、本地化下拉与最大行数限制；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：字段类型增加 MCP 连接、工具与入参三类；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-15T04:05:00.000Z；修改原因/内容：字段类型新增 approver 成员单选；代码来源：AI生成
type NodeFieldType = 'text' | 'number' | 'boolean' | 'textarea' | 'select' | 'localizedSelect' | 'kb' | 'model' | 'agent' | 'json' | 'vars' | 'prompts' | 'textWithVars' | 'selector' | 'conditions' | 'mcpServer' | 'mcpTool' | 'mcpArgs' | 'approver'
interface NodeField {
  key: string
  path: string
  type: NodeFieldType
  options?: string[]
  labelKeys?: Record<string, string>
  maxRows?: number
  min?: number
  max?: number
  step?: number
}

// 按 Dify 节点面板梳理的可编辑属性；json 类型表示该字段本身是结构化对象/数组。
const NODE_FIELDS: Record<string, NodeField[]> = {
  llm: [
    { key: 'model', path: 'model.name', type: 'model' },
    { key: 'temperature', path: 'completion_params.temperature', type: 'number', min: 0, max: 1, step: 0.1 },
    { key: 'promptTemplate', path: 'prompt_template', type: 'prompts' },
    { key: 'structuredOutput', path: 'structured_output_enabled', type: 'boolean' },
  ],
  agent: [
    { key: 'agentId', path: 'agent_id', type: 'agent' },
    { key: 'prompt', path: 'prompt', type: 'textWithVars' },
    { key: 'outputFormat', path: 'output_format', type: 'select', options: ['text', 'json'] },
  ],
  code: [
    { key: 'codeLanguage', path: 'code_language', type: 'select', options: ['python3', 'javascript', 'typescript'] },
    { key: 'code', path: 'code', type: 'textarea' },
    { key: 'inputVars', path: 'variables', type: 'vars' },
    { key: 'outputVars', path: 'outputs', type: 'vars' },
  ],
  'http-request': [
    { key: 'method', path: 'method', type: 'select', options: ['GET', 'POST', 'PUT', 'PATCH', 'DELETE'] },
    { key: 'url', path: 'url', type: 'text' },
    { key: 'headers', path: 'headers', type: 'json' },
    { key: 'params', path: 'params', type: 'json' },
    { key: 'body', path: 'body', type: 'json' },
  ],
  'if-else': [{ key: 'cases', path: 'cases', type: 'conditions' }],
  // 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：知识检索节点接入知识库列表、单条输入变量与中文检索模式，并限制召回条数/阈值下限；代码来源：AI生成
  // 修改人:祝奔；时间：2026-12-11T07:03:08.745Z；修改原因/内容：检索模式文案调整为语义检索与混合检索；代码来源：AI生成
  'knowledge-retrieval': [
    { key: 'datasetIds', path: 'dataset_ids', type: 'kb' },
    { key: 'inputVars', path: 'variables', type: 'vars', maxRows: 1 },
    {
      key: 'retrievalMode',
      path: 'retrieval_mode',
      type: 'localizedSelect',
      options: ['single', 'multiple'],
      labelKeys: { single: 'retrievalModeSemantic', multiple: 'retrievalModeHybrid' },
    },
    { key: 'topK', path: 'multiple_retrieval_config.top_k', type: 'number', min: 1 },
    { key: 'scoreThreshold', path: 'multiple_retrieval_config.score_threshold', type: 'number', min: 0, max: 1, step: 0.05 },
  ],
  'template-transform': [
    { key: 'template', path: 'template', type: 'textarea' },
    { key: 'inputVars', path: 'variables', type: 'vars' },
  ],
  iteration: [
    { key: 'iteratorInput', path: 'iterator_selector', type: 'selector' },
    { key: 'iterationOutput', path: 'output_selector', type: 'selector' },
    { key: 'parallel', path: 'is_parallel', type: 'boolean' },
    // 修改人:祝奔；时间：2026-12-14T07:24:37.246Z；修改原因/内容：最大并行数限制为 1-10，与服务端并行上限一致；代码来源：AI生成
    { key: 'parallelNums', path: 'parallel_nums', type: 'number', min: 1, max: 10 },
    { key: 'errorMethod', path: 'error_handle_mode', type: 'select', options: ['continue-on-error', 'abort'] },
    { key: 'flattenOutput', path: 'flatten_output', type: 'boolean' },
  ],
  tool: [
    { key: 'toolName', path: 'tool_name', type: 'text' },
    { key: 'toolParams', path: 'tool_parameters', type: 'json' },
  ],
  // 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：MCP 节点属性按连接→工具→入参顺序配置；代码来源：AI生成
  mcp: [
    { key: 'mcpServer', path: 'server_id', type: 'mcpServer' },
    { key: 'mcpTool', path: 'tool_name', type: 'mcpTool' },
    { key: 'mcpToolParams', path: 'tool_parameters', type: 'mcpArgs' },
  ],
  answer: [
    { key: 'answer', path: 'answer', type: 'textWithVars' }
  ],
  // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批节点属性：待审产物来源、审批人、超时秒数；代码来源：AI生成
  // 修改人:祝奔；时间：2026-12-15T04:05:00.000Z；修改原因/内容：审批人改为工作区成员下拉单选；代码来源：AI生成
  human: [
    { key: 'materialSelector', path: 'material_selector', type: 'selector' },
    { key: 'approver', path: 'approver', type: 'approver' },
    { key: 'timeoutSecs', path: 'timeout_secs', type: 'number', min: 0 },
  ],
  end: [{ key: 'outputs', path: 'outputs', type: 'vars' }],
}

const nodeFields = computed<NodeField[]>(() => NODE_FIELDS[selectedNode.value?.data?.nodeType] ?? [])

function rawNodeData(): Record<string, any> {
  return (selectedNode.value?.data?.raw?.data ?? {}) as Record<string, any>
}

const nodeDescription = computed(() => String(rawNodeData().desc ?? ''))

const promptItems = computed<Array<Record<string, any>>>(() => {
  const prompts = rawNodeData().prompt_template
  return Array.isArray(prompts) ? prompts : []
})

const selectedIterationId = computed<string | null>(() => {
  const node = selectedNode.value
  const parentId = node ? String(node.data?.raw?.parentId ?? node.parentNode ?? '') : ''
  return parentId || null
})

// 迭代内节点的候选变量范围仅限同一迭代容器，迭代入口标记不提供输出变量。
const iterationScopeNodes = computed<any[] | null>(() => {
  const iterationId = selectedIterationId.value
  if (!iterationId) return null
  return nodes.value.filter((n) => String(n.data?.raw?.parentId ?? n.parentNode ?? '') === String(iterationId)
    && n.data?.nodeType !== 'iteration-start')
})

const upstreamNodes = computed<any[]>(() => {
  if (!selectedNodeId.value) return []
  const scopeNodes = iterationScopeNodes.value
  const allowed = scopeNodes ? new Set(scopeNodes.map((n) => String(n.id))) : null
  const found = new Set<string>()
  let frontier = [String(selectedNodeId.value)]
  while (frontier.length) {
    const next: string[] = []
    edges.value.forEach((edge: any) => {
      if (frontier.includes(String(edge.target)) && !found.has(String(edge.source))) {
        if (allowed && !allowed.has(String(edge.source))) return
        found.add(String(edge.source))
        next.push(String(edge.source))
      }
    })
    frontier = next
  }
  const candidatePool = scopeNodes ?? nodes.value
  const upstream = candidatePool.filter((n) => found.has(String(n.id)))
  // 新建节点可能尚未连线；此时退化为展示同范围内其他节点，保证变量列表可用。
  if (!upstream.length) return candidatePool.filter((n) => String(n.id) !== String(selectedNodeId.value))
  return upstream
})

function nodeOutputFields(node: any): string[] {
  return nodeOutputKeys((node?.data?.raw ?? {}) as any)
}

interface SelectorOption {
  nodeId: string
  nodeTitle: string
  field: string
  label: string
  value: string[]
}

const selectorOptions = computed<SelectorOption[]>(() => {
  const list: SelectorOption[] = []
  upstreamNodes.value.forEach((node) => {
    const nodeId = String(node.id)
    const nodeTitle = String(node.data?.title || node.data?.raw?.data?.title || nodeId)
    nodeOutputFields(node).forEach((field) => {
      list.push({ nodeId, nodeTitle, field, label: `${nodeTitle}.${field}`, value: [nodeId, field] })
    })
  })
  const iterationId = selectedIterationId.value
  if (iterationId) {
    const parent = nodes.value.find((n) => String(n.id) === String(iterationId))
    const nodeTitle = String(parent?.data?.title || parent?.data?.raw?.data?.title || iterationId)
    // 迭代默认变量置顶：item 为当次迭代数据，index 为迭代次数下标。
    const defaults = ['item', 'index'].map((field) => ({
      nodeId: String(iterationId), nodeTitle, field, label: `${nodeTitle}.${field}`, value: [String(iterationId), field],
    }))
    list.unshift(...defaults)
  }
  return list
})

const filteredSelectorOptions = computed<SelectorOption[]>(() => {
  const q = selectorSearch.value.trim().toLowerCase()
  if (!q) return selectorOptions.value
  return selectorOptions.value.filter((opt) => opt.label.toLowerCase().includes(q))
})

const conditionOperatorOptions = computed(() => [
  { value: '=', label: t('difyWorkflow.fields.opEqual') },
  { value: '≠', label: t('difyWorkflow.fields.opNotEqual') },
  { value: '>', label: t('difyWorkflow.fields.opGreater') },
  { value: '<', label: t('difyWorkflow.fields.opLess') },
  { value: '≥', label: t('difyWorkflow.fields.opGreaterEqual') },
  { value: '≤', label: t('difyWorkflow.fields.opLessEqual') },
  { value: 'empty', label: t('difyWorkflow.fields.opEmpty') },
  { value: 'not empty', label: t('difyWorkflow.fields.opNotEmpty') },
])

const filteredConditionOptions = computed<SelectorOption[]>(() => {
  const q = conditionSearch.value.trim().toLowerCase()
  if (!q) return selectorOptions.value
  return selectorOptions.value.filter((opt) => opt.label.toLowerCase().includes(q))
})

const filteredPromptOptions = computed<SelectorOption[]>(() => {
  const q = promptSearch.value.trim().toLowerCase()
  if (!q) return selectorOptions.value
  return selectorOptions.value.filter((opt) => opt.label.toLowerCase().includes(q))
})

const filteredAnswerVarOptions = computed<SelectorOption[]>(() => {
  const q = answerVarSearch.value.trim().toLowerCase()
  if (!q) return selectorOptions.value
  return selectorOptions.value.filter((opt) => opt.label.toLowerCase().includes(q))
})

// 迭代输出只能取迭代容器内部节点的输出变量，不能取迭代外部节点。
const iterationChildVariableOptions = computed<SelectorOption[]>(() => {
  const iterationId = selectedNodeId.value
  if (!iterationId) return []
  const children = nodes.value.filter((n) => String(n.data?.raw?.parentId ?? n.parentNode ?? '') === String(iterationId)
    && n.data?.nodeType !== 'iteration-start')
  const list: SelectorOption[] = []
  children.forEach((node) => {
    const nodeId = String(node.id)
    const nodeTitle = String(node.data?.title || node.data?.raw?.data?.title || nodeId)
    nodeOutputFields(node).forEach((field) => {
      list.push({ nodeId, nodeTitle, field, label: `${nodeTitle}.${field}`, value: [nodeId, field] })
    })
  })
  return list
})

const filteredPickOptions = computed<SelectorOption[]>(() => {
  const source = pickField.value?.path === 'output_selector'
    ? iterationChildVariableOptions.value
    : selectorOptions.value
  const q = pickSearch.value.trim().toLowerCase()
  return q ? source.filter((opt) => opt.label.toLowerCase().includes(q)) : source
})

function selectorLabel(selector: any): string {
  if (!Array.isArray(selector) || !selector.length) return ''
  const nodeId = String(selector[0])
  const node = nodes.value.find((n) => String(n.id) === nodeId)
  const title = node?.data?.title || node?.data?.raw?.data?.title || nodeId
  return [title, ...selector.slice(1).map((part) => String(part))].join('.')
}

function openSelectorMenu(field: NodeField, index: number) {
  selectorField.value = field
  selectorMenuIndex.value = index
  selectorSearch.value = selectorLabel(variableRows(field)[index]?.value_selector) || ''
}

function onSelectorSearch(event: Event) {
  selectorSearch.value = (event.target as HTMLInputElement).value
}

function chooseSelectorOption(option: SelectorOption) {
  const field = selectorField.value
  const index = selectorMenuIndex.value
  if (!field || index === null) return
  const rows = variableRows(field)
  if (!rows[index]) return
  rows[index] = { ...rows[index], value_selector: [...option.value] }
  saveVariableRows(field, rows)
  selectorMenuIndex.value = null
  selectorField.value = null
}

function conditionCases(field: NodeField): Array<Record<string, any>> {
  const cases = getByPath(rawNodeData(), field.path)
  return Array.isArray(cases) ? cases.map((c) => ({ ...c })) : []
}

// 修改人:祝奔；时间：2026-12-14T07:52:13.714Z；修改原因/内容：读取与写入分支内多条件的 AND/OR 组合方式，缺省按 AND；代码来源：AI生成
function caseLogicValue(caseNode: Record<string, any>): 'and' | 'or' {
  return String(caseNode?.logical_operator ?? 'and').toLowerCase() === 'or' ? 'or' : 'and'
}

function updateCaseOperator(field: NodeField, caseIndex: number, event: Event) {
  const value = (event.target as HTMLSelectElement).value
  const cases = conditionCases(field)
  const target = cases[caseIndex]
  if (!target) return
  cases[caseIndex] = { ...target, logical_operator: value === 'or' ? 'or' : 'and' }
  saveConditionCases(field, cases)
}

function saveConditionCases(field: NodeField, cases: Array<Record<string, any>>) {
  const data = { ...rawNodeData() }
  setByPath(data, field.path, cases)
  writeNodeData(data)
}

function updateCondition(field: NodeField, caseIndex: number, condIndex: number, key: string, value: any) {
  const cases = conditionCases(field)
  const conditions = Array.isArray(cases[caseIndex]?.conditions) ? [...cases[caseIndex].conditions] : []
  if (!conditions[condIndex]) return
  conditions[condIndex] = { ...conditions[condIndex], [key]: value }
  cases[caseIndex] = { ...cases[caseIndex], conditions }
  saveConditionCases(field, cases)
}

function addCondition(field: NodeField, caseIndex: number) {
  const cases = conditionCases(field)
  const conditions = Array.isArray(cases[caseIndex]?.conditions) ? [...cases[caseIndex].conditions] : []
  conditions.push({ id: `cond_${Date.now()}`, variable_selector: [], comparison_operator: '=', value: '', value_type: 'string' })
  cases[caseIndex] = { ...cases[caseIndex], conditions }
  saveConditionCases(field, cases)
}

// 修改人:祝奔；时间：2026-12-14T07:46:12.379Z；修改原因/内容：删除最后一个条件时连同整个条件分支一起删除，并清理该分支的连线；代码来源：AI生成
function deleteCondition(field: NodeField, caseIndex: number, condIndex: number) {
  const cases = conditionCases(field)
  const target = cases[caseIndex]
  if (!target) return
  const conditions = Array.isArray(target.conditions) ? [...target.conditions] : []
  // 最后一个条件被删除时，分支已无条件可判断，直接移除整个 case。
  if (conditions.length <= 1) {
    const caseId = String(target.case_id ?? target.id ?? '')
    const nodeId = selectedNodeId.value
    // 分支句柄由 case_id 生成，删除 case 后同步移除该句柄上的连线，避免悬空边。
    const edgeIds = nodeId && caseId
      ? edges.value
        .filter((e: any) => String(e.source) === String(nodeId) && String(e.sourceHandle ?? '') === caseId)
        .map((e: any) => String(e.id))
      : []
    cases.splice(caseIndex, 1)
    saveConditionCases(field, cases)
    edgeIds.forEach((id) => { draftJson.value = deleteEdgeFromGraph(draftJson.value, id) })
    return
  }
  conditions.splice(condIndex, 1)
  cases[caseIndex] = { ...target, conditions }
  saveConditionCases(field, cases)
}

function addConditionCase(field: NodeField) {
  const cases = conditionCases(field)
  const caseId = `case_${Date.now()}`
  cases.push({
    id: caseId,
    case_id: caseId,
    logical_operator: 'and',
    conditions: [{ id: `cond_${Date.now()}`, variable_selector: [], comparison_operator: '=', value: '', value_type: 'string' }],
  })
  saveConditionCases(field, cases)

  const nodeId = selectedNodeId.value
  if (!nodeId) return
  const firstCaseId = String(cases[0]?.case_id ?? '')
  const sourceEdge = edges.value.find((e: any) => String(e.source) === String(nodeId) && String(e.sourceHandle ?? '') === firstCaseId)
  if (!sourceEdge) return
  draftJson.value = connectNodes(draftJson.value, {
    source: String(nodeId),
    sourceHandle: caseId,
    target: String(sourceEdge.target),
    targetHandle: sourceEdge.targetHandle ?? 'target',
  } as Connection)
}

function isVariableValue(value: any): boolean {
  const text = typeof value === 'string' ? value.trim() : ''
  return text.startsWith('{{#') && text.endsWith('#}}')
}

function parseConditionVariable(value: any): [string, string] | null {
  if (!isVariableValue(value)) return null
  const inner = String(value).trim().slice(3, -3)
  const match = selectorOptions.value.find((opt) => inner === `${opt.nodeId}.${opt.field}`)
  if (match) return [match.nodeId, match.field]
  const parts = inner.split('.')
  const nodeId = parts.shift() ?? ''
  return nodeId ? [nodeId, parts.join('.')] : null
}

function conditionValueText(value: any): string {
  const parsed = parseConditionVariable(value)
  if (parsed) return selectorLabel(parsed)
  if (value === null || value === undefined) return ''
  if (typeof value === 'object') {
    try { return JSON.stringify(value) } catch { return String(value) }
  }
  return String(value)
}

function onConditionOperatorChange(field: NodeField, caseIndex: number, condIndex: number, event: Event) {
  updateCondition(field, caseIndex, condIndex, 'comparison_operator', (event.target as HTMLSelectElement).value)
}

function conditionValueSelectValue(value: any): string {
  const parsed = parseConditionVariable(value)
  // 修改人:祝奔；时间：2026-12-10T07:37:17.236Z；修改原因/内容：变量引用解析失败时返回空串，避免下拉框选中值访问空对象；代码来源：AI生成
  return parsed?.[0] ?? ''
}

function onConditionValueSelectChange(field: NodeField, caseIndex: number, condIndex: number, event: Event) {
  const raw = (event.target as HTMLSelectElement).value
  if (!raw) return
  try {
    const [nodeId, fieldName] = raw.split(",") as string[]
    if (!nodeId || !fieldName) return
    updateCondition(field, caseIndex, condIndex, 'value', `{{#${nodeId},${fieldName}#}}`)
  } catch {
    // 非法选项直接忽略
  }
}

function onConditionValueChange(field: NodeField, caseIndex: number, condIndex: number, event: Event) {
  updateCondition(field, caseIndex, condIndex, 'value', (event.target as HTMLInputElement).value)
}

function setConditionValueMode(field: NodeField, caseIndex: number, condIndex: number, mode: 'constant' | 'variable') {
  const cases = conditionCases(field)
  const conditions = Array.isArray(cases[caseIndex]?.conditions) ? [...cases[caseIndex].conditions] : []
  const current = conditions[condIndex]?.value
  if (mode === 'variable' && !isVariableValue(current)) {
    const first = selectorOptions.value[0]
    conditions[condIndex] = {
      ...conditions[condIndex],
      value: first ? `{{#${first.nodeId}.${first.field}#}}` : '{{#.#}}',
    }
  } else if (mode === 'constant' && isVariableValue(current)) {
    conditions[condIndex] = { ...conditions[condIndex], value: '' }
  }
  cases[caseIndex] = { ...cases[caseIndex], conditions }
  saveConditionCases(field, cases)
}

function onConditionSearch(event: Event) {
  conditionSearch.value = (event.target as HTMLInputElement).value
}

function openConditionMenu(kind: 'left' | 'value', caseIndex: number, condIndex: number, force = false) {
  const same = conditionMenu.value?.kind === kind
    && conditionMenu.value.caseIndex === caseIndex
    && conditionMenu.value.condIndex === condIndex
  conditionMenu.value = force || !same ? { kind, caseIndex, condIndex } : null
  conditionSearch.value = ''
}

function chooseConditionVariable(field: NodeField, caseIndex: number, condIndex: number, option: SelectorOption) {
  updateCondition(field, caseIndex, condIndex, 'variable_selector', [...option.value])
  conditionMenu.value = null
  conditionSearch.value = ''
}

const variableTypeOptions = ['string', 'number', 'boolean', 'object', 'array[string]', 'array[object]', 'array[number]']

function isMapField(field: NodeField): boolean {
  const value = getByPath(rawNodeData(), field.path)
  return !!value && typeof value === 'object' && !Array.isArray(value)
}

function variableRows(field: NodeField): Array<Record<string, any>> {
  const value = getByPath(rawNodeData(), field.path)
  if (Array.isArray(value)) return value.map((v) => ({ ...v }))
  if (value && typeof value === 'object') {
    return Object.entries(value).map(([key, val]: [string, any]) => ({
      __key: key,
      name: key,
      variable: key,
      type: val?.type ?? 'string',
      children: val?.children ?? null,
    }))
  }
  return []
}

function saveVariableRows(field: NodeField, rows: Array<Record<string, any>>) {
  const data = { ...rawNodeData() }
  const current = getByPath(data, field.path)
  if (current && typeof current === 'object' && !Array.isArray(current)) {
    const obj: Record<string, any> = {}
    rows.forEach((row) => {
      const key = String(row.__key ?? row.name ?? row.variable ?? '').trim()
      if (!key) return
      obj[key] = { ...(current[key] ?? {}), type: row.type ?? 'string', children: row.children ?? null }
    })
    setByPath(data, field.path, obj)
  } else {
    setByPath(data, field.path, rows.map((row) => {
      const copy = { ...row }
      delete copy.__key
      return copy
    }))
  }
  writeNodeData(data)
}

function updateVariableRow(field: NodeField, index: number, key: string, event: Event) {
  const rows = variableRows(field)
  if (!rows[index]) return
  rows[index] = { ...rows[index], [key]: (event.target as HTMLInputElement | HTMLSelectElement).value }
  saveVariableRows(field, rows)
}

function nextVariableName(rows: Array<Record<string, any>>): string {
  const used = new Set(rows.map((r) => String(r.__key ?? r.variable ?? r.name ?? '')))
  let i = 1
  while (used.has(`output_${i}`)) i += 1
  return `output_${i}`
}

function addVariableRow(field: NodeField) {
  const rows = variableRows(field)
  // 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：知识检索节点的输入变量只允许一条；代码来源：AI生成
  if (field.maxRows && rows.length >= field.maxRows) return
  const name = nextVariableName(rows)
  rows.push(isMapField(field)
    ? { __key: name, name, type: 'string', children: null }
    : { variable: name, value_type: 'string', value_selector: [] })
  saveVariableRows(field, rows)
}

function deleteVariableRow(field: NodeField, index: number) {
  const rows = variableRows(field)
  rows.splice(index, 1)
  saveVariableRows(field, rows)
}

const debugVariables = computed<Array<Record<string, any>>>(() => {
  const start = nodes.value.find((n) => n.data?.nodeType === 'start')
  const variables = start?.data?.raw?.data?.variables
  return Array.isArray(variables) ? variables : []
})

const modelSelectOptions = computed(() => {
  const list = [...modelOptions.value]
  const model = getByPath(rawNodeData(), 'model') ?? {}
  const provider = String(model.provider ?? '')
  const name = String(model.name ?? '')
  if (provider && name && !list.some((o) => o.provider === provider && o.modelName === name)) {
    list.unshift({ provider, modelName: name, label: `${provider}/${name}`, value: JSON.stringify([provider, name]) })
  }
  return list
})

const filtered = computed<DifyWorkflowSummary[]>(() => {
  const q = searchInput.value.trim().toLowerCase()
  if (!q) return workflows.value
  return workflows.value.filter((wf) => (wf.name || '').toLowerCase().includes(q))
})

const pagedWorkflows = computed<DifyWorkflowSummary[]>(() => {
  const start = (page.value - 1) * size.value
  return filtered.value.slice(start, start + size.value)
})

watch(searchInput, () => { page.value = 1 })
watch(() => workflows.value.length, () => { page.value = 1 })

// 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：卡片与编辑弹框共用图标视觉计算参数类型；代码来源：AI生成
interface CardIconLike { id?: number | null; name?: string | null }
function cardInitial(wf: CardIconLike): string {
  return kbInitial({ name: wf.name ?? undefined })
}

function cardIconStyle(wf: CardIconLike): Record<string, string> {
  const like = { id: wf.id ?? 0, name: wf.name ?? undefined }
  return { background: kbAccent(like), color: kbAccentFg(like) }
}

function formatRelativeTime(value?: string | null): string {
  if (!value) return t('difyWorkflow.notModified')
  return relativeTime(value, locale.value.startsWith('zh')) || t('difyWorkflow.notModified')
}

function nodeTypeLabel(type: string): string {
  const key = `difyWorkflow.nodeTypes.${type}`
  const label = t(key, '')
  return label && label !== key ? label : type
}

function modeLabel(mode: string): string {
  return mode === 'advanced-chat'
    ? t('difyWorkflow.modeAdvancedChat')
    : t('difyWorkflow.modeWorkflow')
}

function formatTime(value?: string | null): string {
  if (!value) return t('difyWorkflow.notModified')
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString()
}

// 修改人:祝奔；时间：2026-12-14T09:04:19.000Z；修改原因/内容：运行时间按年-月-日 时:分:秒固定格式展示，避免相对时间无法判断具体时刻；代码来源：AI生成
function formatDateTime(value?: string | null): string {
  if (!value) return t('difyWorkflow.notModified')
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const pad = (part: number) => String(part).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function workspaceId(): string {
  return localStorage.getItem('mc-workspace-id') ?? '1'
}

function notify(message: string) {
  toast.value = message
  window.setTimeout(() => { toast.value = '' }, 2600)
}

// 修改人:祝奔；时间：2026-12-24T07:07:34.596Z；修改原因/内容：判断指定入口的抽屉是否打开（含由该入口进入的运行详情），供再次点击按钮时关闭；代码来源：AI生成
function isDrawerOpenFor(mode: 'chat' | 'history' | 'versions'): boolean {
  if (!debugOpen.value) return false
  return drawerMode.value === mode
    || (drawerMode.value === 'detail' && detailReturnMode.value === mode)
}

async function reload() {
  // 修改人:祝奔；时间：2026-12-24T07:07:34.596Z；修改原因/内容：刷新时关闭抽屉，避免残留非本流程的抽屉；代码来源：AI生成
  closeDebugDrawer()
  try {
    const res = await difyWorkflowApi.list(workspaceId())
    workflows.value = (res.data as unknown as DifyWorkflowSummary[]) ?? []
    // 修改人:祝奔；时间：2026-12-16T02:12:15.564Z；修改原因/内容：卡片列表刷新时同步刷新待审批个数气泡；代码来源：AI生成
    void loadPendingApprovalCounts()
    if (selectedId.value) {
      const current = workflows.value.find((w) => w.id === selectedId.value)
      if (current) selected.value = current
      else backToList()
    }
  } catch {
    notify(t('difyWorkflow.errors.loadFailed'))
  }
}

// 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：进入编辑器时异步读取线上版本，用于版本徽标展示；代码来源：AI生成
async function loadPublished(id: number) {
  try {
    const res = await difyWorkflowApi.getPublished(id)
    publishedInfo.value = (res.data as DifyPublishedWorkflow | null) ?? null
  } catch {
    publishedInfo.value = null
  }
}

async function select(id: number) {
  // 修改人:祝奔；时间：2026-12-24T07:07:34.596Z；修改原因/内容：切换工作流时关闭抽屉，防止非本流程的抽屉打开；代码来源：AI生成
  closeDebugDrawer()
  selectedId.value = id
  try {
    const res = await difyWorkflowApi.get(id)
    const wf = (res.data as unknown as DifyWorkflowSummary) ?? null
    selected.value = wf
    draftJson.value = wf?.draftJson ?? ''
    diagnostics.value = []
    publishedInfo.value = null
    selectedNodeId.value = null
    openMenuId.value = null
    canvasMenu.value = null
    selectorMenuIndex.value = null
    // 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：切换工作流时退出历史版本查看态；代码来源：AI生成
    viewingRevision.value = null
    view.value = 'editor'
    void loadPublished(id)
  } catch {
    notify(t('difyWorkflow.errors.loadFailed'))
  }
}

function openWorkflow(wf: DifyWorkflowSummary) {
  void select(wf.id)
}

// 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：卡片右下角编辑改为弹框修改名称、描述与图标，不再直接进入画布；代码来源：AI生成
function editWorkflow(wf: DifyWorkflowSummary) {
  openMenuId.value = null
  metaEditForm.value = {
    id: wf.id,
    name: wf.name ?? '',
    description: wf.description ?? '',
    icon: wf.icon ?? '',
  }
  iconPickerOpen.value = false
  metaEditOpen.value = true
}

async function saveMetaEdit() {
  const name = metaEditForm.value.name.trim()
  if (!name) {
    notify(t('difyWorkflow.errors.invalidName'))
    return
  }
  busy.value = true
  try {
    await difyWorkflowApi.updateMeta(metaEditForm.value.id, {
      name,
      description: metaEditForm.value.description,
      icon: metaEditForm.value.icon,
    })
    metaEditOpen.value = false
    iconPickerOpen.value = false
    await reload()
    notify(t('difyWorkflow.editMetaSuccess'))
  } catch {
    notify(t('difyWorkflow.errors.updateMetaFailed'))
  } finally {
    busy.value = false
  }
}

function backToList() {
  // 修改人:祝奔；时间：2026-12-24T07:07:34.596Z；修改原因/内容：返回列表时关闭抽屉，防止非本流程的抽屉残留；代码来源：AI生成
  closeDebugDrawer()
  view.value = 'list'
  selectedId.value = null
  selected.value = null
  draftJson.value = ''
  diagnostics.value = []
  publishedInfo.value = null
  selectedNodeId.value = null
  openMenuId.value = null
  canvasMenu.value = null
  selectorMenuIndex.value = null
  // 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：返回列表时退出历史版本查看态；代码来源：AI生成
  viewingRevision.value = null
}

function toggleMenu(id: number) {
  openMenuId.value = openMenuId.value === id ? null : id
}

function closeMenus() {
  openMenuId.value = null
  canvasMenu.value = null
  selectorMenuIndex.value = null
  selectorField.value = null
  promptMenuIndex.value = null
  answerVarMenuOpen.value = false
  pickMenuOpen.value = false
  conditionMenu.value = null
  // 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：关闭菜单时同步关闭 MCP 入参变量菜单；代码来源：AI生成
  mcpArgMenuIndex.value = null
  // 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：关闭菜单时同步关闭版本更多操作菜单；代码来源：AI生成
  revisionMenuId.value = null
}

// 修改人:祝奔；时间：2026-12-14T09:32:41.000Z；修改原因/内容：历史版本只读，统一禁用画布右键菜单避免误改草稿；代码来源：AI生成
function onPaneContextMenu(event: MouseEvent) {
  if (canvasReadonly.value) return
  event.preventDefault()
  // 节点/连线上的右键由各自处理器负责，避免冒泡到画布后被“添加节点”菜单覆盖。
  const target = event.target as HTMLElement | null
  if (target?.closest?.('.vue-flow__edge, .vue-flow__node')) return
  openMenuId.value = null
  const position = flowRef.value?.screenToFlowCoordinate?.({ x: event.clientX, y: event.clientY })
  canvasMenu.value = {
    kind: 'add',
    x: Math.min(event.clientX, window.innerWidth - 180),
    y: Math.min(event.clientY, window.innerHeight - 260),
    position: position ?? { x: 320, y: 200 + nodes.value.length * 30 },
  }
}

function onEdgeContextMenu({ event, edge }: any) {
  if (canvasReadonly.value) return
  event.preventDefault()
  event.stopPropagation?.()
  openMenuId.value = null
  canvasMenu.value = {
    kind: 'edge',
    x: Math.min(event.clientX, window.innerWidth - 180),
    y: Math.min(event.clientY, window.innerHeight - 80),
    edgeId: edge.id,
  }
}

function onNodeContextMenu({ event, node }: any) {
  if (canvasReadonly.value) return
  event.preventDefault()
  event.stopPropagation?.()
  openMenuId.value = null
  canvasMenu.value = {
    kind: 'node',
    x: Math.min(event.clientX, window.innerWidth - 180),
    y: Math.min(event.clientY, window.innerHeight - 120),
    nodeId: String(node.id),
  }
}

function editNodeAtMenu() {
  const nodeId = canvasMenu.value?.nodeId
  canvasMenu.value = null
  if (!nodeId) return
  selectedNodeId.value = nodeId
}

function copyNodeAtMenu() {
  const nodeId = canvasMenu.value?.nodeId
  canvasMenu.value = null
  if (!nodeId) return
  draftJson.value = copyNodeInGraph(draftJson.value, nodeId, 40, t('difyWorkflow.copySuffix'))
}

function deleteNodeAtMenu() {
  const nodeId = canvasMenu.value?.nodeId
  canvasMenu.value = null
  if (!nodeId) return
  if (selectedNodeId.value === nodeId) selectedNodeId.value = null
  draftJson.value = deleteNodeFromGraph(draftJson.value, nodeId)
}

function addNodeAtMenu(type: string) {
  const position = canvasMenu.value?.position ?? { x: 320, y: 200 + nodes.value.length * 30 }
  canvasMenu.value = null
  draftJson.value = addNodeToGraph(draftJson.value, type, position)
}

function deleteEdgeAtMenu() {
  const edgeId = canvasMenu.value?.edgeId
  canvasMenu.value = null
  if (!edgeId) return
  draftJson.value = deleteEdgeFromGraph(draftJson.value, edgeId)
}

async function createWorkflow() {
  const name = newWorkflow.value.name.trim()
  if (!name) {
    notify(t('difyWorkflow.errors.invalidName'))
    return
  }
  busy.value = true
  try {
    const res = await difyWorkflowApi.create({
      name,
      description: newWorkflow.value.description,
      mode: newWorkflow.value.mode,
    })
    const created = res.data as unknown as DifyWorkflowSummary
    // 服务端新建草稿为空图；先写入开始节点，保证首次进入即显示可编辑画布。
    const initialDraft = addNodeToGraph('{}', 'start', { x: 320, y: 200 })
    try {
      await difyWorkflowApi.saveDraft(created.id, initialDraft, created.importedDslVersion ?? undefined)
    } catch {
      // 初始草稿保存失败不阻断进入画布，下方仍会本地展示开始节点。
    }
    createOpen.value = false
    newWorkflow.value = { name: '', description: '', mode: 'workflow' }
    await reload()
    await select(created.id)
    if (!selected.value?.draftJson || selected.value.draftJson === '{}') draftJson.value = initialDraft
    notify(t('difyWorkflow.createSuccess'))
  } catch {
    notify(t('difyWorkflow.errors.createFailed'))
  } finally {
    busy.value = false
  }
}

function openCreate() {
  createOpen.value = true
  newWorkflow.value = { name: '', description: '', mode: 'workflow' }
}

async function copyWorkflow(wf: DifyWorkflowSummary) {
  openMenuId.value = null
  busy.value = true
  try {
    await difyWorkflowApi.copy(wf.id)
    await reload()
    notify(t('difyWorkflow.copySuccess'))
  } catch {
    notify(t('difyWorkflow.errors.copyFailed'))
  } finally {
    busy.value = false
  }
}

async function deleteWorkflow(wf: DifyWorkflowSummary) {
  openMenuId.value = null
  const ok = await mcConfirm({
    title: t('difyWorkflow.actions.delete'),
    message: t('difyWorkflow.deleteConfirm', { name: wf.name || t('difyWorkflow.unnamed') }),
    tone: 'danger',
  })
  if (!ok) return
  busy.value = true
  try {
    await difyWorkflowApi.remove(wf.id)
    if (selectedId.value === wf.id) backToList()
    await reload()
    notify(t('difyWorkflow.deleteSuccess'))
  } catch {
    notify(t('difyWorkflow.errors.deleteFailed'))
  } finally {
    busy.value = false
  }
}

function resetImport() {
  importTarget.value = null
  importFileName.value = ''
  importYaml.value = ''
  if (fileInput.value) fileInput.value.value = ''
}

function openGlobalImport() {
  resetImport()
  importOpen.value = true
}

function openCardImport(wf: DifyWorkflowSummary) {
  openMenuId.value = null
  resetImport()
  importTarget.value = wf
  importOpen.value = true
}

async function onImportFileChange(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0] ?? null
  input.value = ''
  if (!file) return
  if (!file.name.toLowerCase().endsWith('.yml')) {
    importYaml.value = ''
    importFileName.value = ''
    notify(t('difyWorkflow.errors.invalidYml'))
    return
  }
  importFileName.value = file.name
  importYaml.value = await file.text()
}

async function confirmImport() {
  if (!importYaml.value.trim()) return
  busy.value = true
  const target = importTarget.value
  try {
    if (target) {
      await difyWorkflowApi.importInto(target.id, importYaml.value)
      await reload()
      if (selectedId.value === target.id) await select(target.id)
      notify(t('difyWorkflow.importIntoSuccess'))
    } else {
      const res = await difyWorkflowApi.importDsl(importYaml.value)
      const created = res.data as unknown as DifyWorkflowSummary
      await reload()
      await select(created.id)
      notify(t('difyWorkflow.importSuccess'))
    }
    importOpen.value = false
    resetImport()
  } catch {
    notify(target ? t('difyWorkflow.errors.importIntoFailed') : t('difyWorkflow.errors.importFailed'))
  } finally {
    busy.value = false
  }
}

watch(draftJson, (value) => {
  // 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：草稿变化后清除过期运行标记，避免状态与画布不匹配；代码来源：AI生成
  if (hasRunTrace.value) clearRunTrace()
  const parsed = buildGraph(value)
  nodes.value = parsed.nodes
  edges.value = parsed.edges
  if (selectedNodeId.value && !parsed.nodes.some((n) => n.id === selectedNodeId.value)) {
    selectedNodeId.value = null
  }
})

watch(selectedNode, (node) => {
  const data = node?.data
  selectedNodeTitle.value = data?.title ?? ''
  // 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：切换节点时恢复 MCP 工具与入参配置；代码来源：AI生成
  restoreMcpArgs()
})

async function persistDraft() {
  if (!selected.value) throw new Error(t('difyWorkflow.errors.saveFailed'))
  const graphJson = graphToJson(nodes.value, edges.value, draftJson.value)
  const res = await difyWorkflowApi.saveDraft(selected.value.id, graphJson, selected.value.importedDslVersion ?? undefined)
  draftJson.value = graphJson
  // 修改人:祝奔；时间：2026-12-14T06:24:39.104Z；修改原因/内容：dirty 以后端图内容比较结果为准，避免调试/重复保存误报；代码来源：AI生成
  const saved = res.data as DifyWorkflowSummary | null
  if (saved?.dirty != null) selected.value.dirty = saved.dirty
}

async function saveDraft() {
  if (!selected.value) return
  busy.value = true
  try {
    await persistDraft()
    notify(t('difyWorkflow.saveSuccess'))
  } catch {
    notify(t('difyWorkflow.errors.saveFailed'))
  } finally {
    busy.value = false
  }
}

async function compile() {
  if (!selected.value) return
  busy.value = true
  try {
    const res = await difyWorkflowApi.compile(selected.value.id)
    const result = res.data as unknown as DifyCompileResult
    diagnostics.value = result?.diagnostics ?? []
    if (!diagnostics.value.length) notify(t('difyWorkflow.compileOk'))
  } catch {
    notify(t('difyWorkflow.errors.compileFailed'))
  } finally {
    busy.value = false
  }
}

// 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：发布前先保存画布草稿，服务端编译校验通过后生成新的发布修订；代码来源：AI生成
function openPublish() {
  if (!selected.value || busy.value) return
  publishNote.value = ''
  publishOpen.value = true
}

async function confirmPublish() {
  if (!selected.value || busy.value) return
  const id = selected.value.id
  busy.value = true
  try {
    await persistDraft()
    await difyWorkflowApi.publish(id, publishNote.value.trim() || undefined)
    publishOpen.value = false
    publishNote.value = ''
    await reload()
    await select(id)
    notify(t('difyWorkflow.publishSuccess'))
  } catch {
    notify(t('difyWorkflow.errors.publishFailed'))
  } finally {
    busy.value = false
  }
}

// 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：运行记录查询、筛选与详情复用逻辑；代码来源：AI生成
const historyFilterOptions = computed(() => [
  { value: 'ALL' as const, label: t('difyWorkflow.historyAll') },
  { value: 'DEBUG' as const, label: t('difyWorkflow.historyDebug') },
  { value: 'PUBLISHED' as const, label: t('difyWorkflow.historyPublished') },
])

// 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：运行记录入口改由画布顶部传入当前工作流，并重置为近7天；代码来源：AI生成
function openRunHistory(wf: DifyWorkflowSummary | null) {
  if (!wf) return
  // 修改人:祝奔；时间：2026-12-24T07:07:34.596Z；修改原因/内容：再次点击运行记录按钮时关闭抽屉；代码来源：AI生成
  if (isDrawerOpenFor('history')) {
    closeDebugDrawer()
    return
  }
  // 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：切换到运行记录时先退出历史版本查看态；代码来源：AI生成
  if (viewingRevision.value) backToDraft()
  openMenuId.value = null
  historyWorkflow.value = wf
  historyFilter.value = 'ALL'
  historyDateRange.value = defaultHistoryDateRange()
  // 修改人:祝奔；时间：2026-12-14T09:08:39.000Z；修改原因/内容：重新打开运行记录时回到第一页；代码来源：AI生成
  historyPage.value = 1
  historyTotal.value = 0
  // 修改人:祝奔；时间：2026-12-14T09:04:19.000Z；修改原因/内容：重新打开运行记录时清除上一次的高亮；代码来源：AI生成
  viewedRunId.value = null
  historyRuns.value = []
  detailReturnMode.value = 'history'
  drawerMode.value = 'history'
  debugOpen.value = true
  void loadHistoryRuns()
}

// 修改人:祝奔；时间：2026-12-14T09:08:39.000Z；修改原因/内容：筛选或日期变化后回到第一页再查询；代码来源：AI生成
function changeHistoryFilter(value: 'ALL' | 'DEBUG' | 'PUBLISHED') {
  historyFilter.value = value
  historyPage.value = 1
  void loadHistoryRuns()
}

function onHistoryDateChange() {
  historyPage.value = 1
  void loadHistoryRuns()
}

async function loadHistoryRuns() {
  if (!historyWorkflow.value) return
  historyLoading.value = true
  try {
    const runType = historyFilter.value === 'ALL' ? undefined : historyFilter.value
    // 修改人:祝奔；时间：2026-12-14T09:08:39.000Z；修改原因/内容：按分页参数查询并接收总数；代码来源：AI生成
    const [startDate, endDate] = historyDateRange.value ?? []
    const res = await difyWorkflowApi.listRuns(historyWorkflow.value.id, {
      runType,
      startDate,
      endDate,
      page: historyPage.value,
      size: historySize.value,
    })
    historyRuns.value = res.data?.records ?? []
    historyTotal.value = Number(res.data?.total ?? 0)
  } catch {
    historyRuns.value = []
    historyTotal.value = 0
    notify(t('difyWorkflow.historyLoadFailed'))
  } finally {
    historyLoading.value = false
  }
}

async function openHistoryRunDetail(runId: string) {
  // 修改人:祝奔；时间：2026-12-14T09:04:19.000Z；修改原因/内容：打开详情即标记该行，返回列表后仍可识别已查看记录；代码来源：AI生成
  viewedRunId.value = runId
  historyLoading.value = true
  try {
    const res = await difyWorkflowApi.getRun(runId)
    const result = res.data
    detailData.value = {
      runId: result?.runId ?? runId,
      state: result?.state ?? 'FAILED',
      elapsedMs: result?.elapsedMs ?? null,
      failedNodeId: result?.failedNodeId ?? null,
      executions: result?.nodeExecutions ?? [],
    }
    detailReturnMode.value = 'history'
    drawerMode.value = 'detail'
  } catch {
    notify(t('difyWorkflow.historyDetailFailed'))
  } finally {
    historyLoading.value = false
  }
}

// 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：版本历史抽屉的查询、查看、应用与导出逻辑；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批待办列表、详情读取与通过/驳回处理；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-15T04:30:00.000Z；修改原因/内容：运行记录状态文案：待审批展示审批人，其余按成功/失败展示；代码来源：AI生成
function runStatusClass(state: string): string {
  if (state === 'COMPLETED') return 'ok'
  if (state === 'WAITING_APPROVAL') return 'pending'
  if (state === 'RUNNING') return 'running'
  return 'error'
}

function runStatusText(run: { state: string; approver?: string | null }): string {
  if (run.state === 'COMPLETED') return t('difyWorkflow.historySuccess')
  if (run.state === 'WAITING_APPROVAL') {
    return run.approver
      ? t('difyWorkflow.historyWaitingApprovalBy', { name: run.approver })
      : t('difyWorkflow.historyWaitingApproval')
  }
  if (run.state === 'RUNNING') return t('difyWorkflow.historyRunning')
  return t('difyWorkflow.historyFailed')
}

function approvalStatusText(row: { status?: string | null; decision?: string | null }): string {
  const decision = String(row.decision ?? '').toUpperCase()
  if (decision === 'APPROVED') return t('difyWorkflow.approvalDecisionApproved')
  if (decision === 'REJECTED') return t('difyWorkflow.approvalDecisionRejected')
  if (String(row.status ?? '').toUpperCase() === 'PENDING') return t('difyWorkflow.approvalDecisionPending')
  return String(row.status ?? '')
}

function approvalStatusClass(row: { status?: string | null; decision?: string | null }): string {
  const decision = String(row.decision ?? '').toUpperCase()
  if (decision === 'APPROVED') return 'ok'
  if (decision === 'REJECTED') return 'error'
  return 'pending'
}

// 修改人:祝奔；时间：2026-12-25T10:30:39.041Z；修改原因/内容：审批弹框支持按流程 id 过滤，workflowId 为空时查全部工作流；代码来源：AI生成
function openApprovals(workflowId: number | null = null, workflowName = '') {
  approvalWorkflowId.value = workflowId
  approvalWorkflowName.value = workflowName
  approvalPage.value = 1
  approvalDateRange.value = defaultApprovalDateRange()
  approvalSelectedId.value = null
  approvalDetail.value = null
  approvalComment.value = ''
  // 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：重新打开审批弹框时清理上一轮 SSE 流与续跑进度；代码来源：AI生成
  disconnectApprovalStream()
  approvalProgress.value = []
  approvalResumeText.value = ''
  approvalStreaming.value = false
  approvalOpen.value = true
  void loadApprovals()
}

function onApprovalDateChange() {
  approvalPage.value = 1
  void loadApprovals()
}

// 修改人:祝奔；时间：2026-12-16T02:12:15.564Z；修改原因/内容：加载当前用户全部待审批并按工作流聚合计数，供卡片气泡展示；超过单页上限时按 99+ 显示；代码来源：AI生成
async function loadPendingApprovalCounts() {
  try {
    const res = await difyWorkflowApi.listApprovals({ page: 1, size: 100 })
    const counts: Record<string, number> = {}
    ;(res.data?.records ?? []).forEach((row) => {
      if (!row.workflowId) return
      counts[row.workflowId] = (counts[row.workflowId] ?? 0) + 1
    })
    pendingApprovalCounts.value = counts
  } catch {
    pendingApprovalCounts.value = {}
  }
}

function pendingApprovalCount(wf: DifyWorkflowSummary): number {
  return pendingApprovalCounts.value[String(wf.id)] ?? 0
}

// 修改人:祝奔；时间：2026-12-16T02:12:15.564Z；修改原因/内容：点击卡片待审批气泡直接打开审批弹框，不进入编辑器；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-25T10:30:39.041Z；修改原因/内容：点击工作流卡片待审批气泡时按该流程 id 过滤待审批列表；代码来源：AI生成
function openWorkflowApprovals(wf: DifyWorkflowSummary) {
  openApprovals(wf.id, wf.name)
}

async function loadApprovals() {
  approvalLoading.value = true
  try {
    const [startDate, endDate] = approvalDateRange.value ?? []
    const res = await difyWorkflowApi.listApprovals({
      // 修改人:祝奔；时间：2026-12-25T10:30:39.041Z；修改原因/内容：按流程 id 过滤待审批查询；代码来源：AI生成
      workflowId: approvalWorkflowId.value ?? undefined,
      startDate, endDate, page: approvalPage.value, size: approvalSize.value,
    })
    approvalRows.value = res.data?.records ?? []
    approvalTotal.value = Number(res.data?.total ?? 0)
  } catch {
    approvalRows.value = []
    approvalTotal.value = 0
    notify(t('difyWorkflow.approvalLoadFailed'))
  } finally {
    approvalLoading.value = false
  }
}

async function openApprovalDetail(row: DifyApprovalSummary) {
  approvalSelectedId.value = row.pauseId
  approvalComment.value = ''
  // 修改人:祝奔；时间：2026-12-15T06:40:00.000Z；修改原因/内容：切换待办时默认展示渲染预览；代码来源：AI生成
  approvalShowRaw.value = false
  // 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：切换待办时断开上一条流的续跑进度；代码来源：AI生成
  disconnectApprovalStream()
  approvalProgress.value = []
  approvalResumeText.value = ''
  approvalStreaming.value = false
  try {
    const res = await difyWorkflowApi.getApproval(row.pauseId)
    approvalDetail.value = res.data ?? null
  } catch {
    approvalDetail.value = null
    notify(t('difyWorkflow.approvalLoadFailed'))
  }
}

// 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：审批决策 SSE 连接清理与详情刷新辅助；代码来源：AI生成
function disconnectApprovalStream() {
  approvalUnsubscribers.forEach((off) => off())
  approvalUnsubscribers = []
  if (approvalStream) {
    approvalStream.disconnect()
    approvalStream = null
  }
}

async function refreshApprovalDetail(pauseId: string) {
  try {
    const res = await difyWorkflowApi.getApproval(pauseId)
    if (approvalDetail.value?.pauseId === pauseId) approvalDetail.value = res.data ?? null
  } catch {
    // 详情刷新失败不回滚已提交的决策，下次打开待办列表会重新加载
  }
}

// 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：审批决策改为 SSE：结算落库后立刻解除按钮禁用，后续专家节点进度通过同一 runId 流实时展示；代码来源：AI生成
async function submitApproval(decision: 'APPROVE' | 'REJECT') {
  const detail = approvalDetail.value
  if (!detail || approvalBusy.value) return
  const pauseId = detail.pauseId
  const comment = approvalComment.value
  approvalBusy.value = true
  approvalProgress.value = []
  approvalResumeText.value = ''
  approvalStreaming.value = true
  disconnectApprovalStream()
  // 立即反馈，不再让按钮长时间停留在灰色的等待态
  notify(t('difyWorkflow.approvalSubmitted'))

  const stream = createDifyApprovalDecideStream(pauseId)
  approvalStream = stream
  const on = (event: Parameters<typeof stream.on>[0], handler: (data: any) => void) => {
    approvalUnsubscribers.push(stream.on(event, handler))
  }

  // 结算已在请求线程完成：收到 stream_started 即恢复按钮并切走审批操作区
  on('stream_started', (data) => {
    approvalBusy.value = false
    const settled = String(data?.decision ?? '').toUpperCase() === 'REJECTED' ? 'REJECTED' : 'APPROVED'
    if (approvalDetail.value?.pauseId === pauseId) {
      approvalDetail.value = { ...approvalDetail.value, status: settled, decision: settled }
    }
    void loadApprovals()
    // 修改人:祝奔；时间：2026-12-16T02:12:15.564Z；修改原因/内容：决策落库后立即刷新卡片待审批个数；代码来源：AI生成
    void loadPendingApprovalCounts()
  })
  on('node_start', (data) => {
    const nodeId = String(data?.nodeId ?? '')
    if (!nodeId) return
    const existing = approvalProgress.value.find((n) => n.nodeId === nodeId)
    if (existing) {
      existing.status = 'RUNNING'
      return
    }
    approvalProgress.value.push({
      nodeId,
      nodeType: String(data?.nodeType ?? ''),
      title: String(data?.title ?? data?.nodeType ?? nodeId),
      status: 'RUNNING',
    })
  })
  on('node_complete', (data) => {
    const nodeId = String(data?.nodeId ?? '')
    if (!nodeId) return
    const patch = {
      status: String(data?.status ?? ''),
      elapsedMs: data?.elapsedMs ?? null,
      errorMessage: data?.errorMessage ?? null,
    }
    const existing = approvalProgress.value.find((n) => n.nodeId === nodeId)
    if (existing) Object.assign(existing, patch)
    else approvalProgress.value.push({
      nodeId,
      nodeType: String(data?.nodeType ?? ''),
      title: String(data?.nodeType ?? nodeId),
      ...patch,
    })
  })
  on('content_delta', (data) => {
    const delta = typeof data?.delta === 'string' ? data.delta : ''
    if (delta) approvalResumeText.value += delta
  })
  on('thinking_delta', (data) => {
    const delta = typeof data?.delta === 'string' ? data.delta : ''
    if (delta) approvalResumeText.value += delta
  })
  on('done', (data) => {
    approvalStreaming.value = false
    approvalBusy.value = false
    notify(String(data?.state ?? '').toUpperCase() === 'FAILED'
      ? t('difyWorkflow.approvalResumeFailed')
      : t(decision === 'APPROVE' ? 'difyWorkflow.approvalApprovedToast' : 'difyWorkflow.approvalRejectedToast'))
    void refreshApprovalDetail(pauseId)
    void loadPendingApprovalCounts()
  })
  on('error', (data) => {
    approvalStreaming.value = false
    approvalBusy.value = false
    notify(`${t('difyWorkflow.approvalResumeFailed')}: ${data?.message ?? ''}`)
    void refreshApprovalDetail(pauseId)
  })

  try {
    // connect 会等流关闭才 resolve，这里不阻塞界面，状态由事件处理器驱动
    void stream.connect({ decision, comment }).catch(() => {
      approvalBusy.value = false
      approvalStreaming.value = false
      notify(t('difyWorkflow.approvalDecideFailed'))
    })
  } catch {
    approvalBusy.value = false
    approvalStreaming.value = false
    notify(t('difyWorkflow.approvalDecideFailed'))
  }
}

watch(approvalOpen, (open) => {
  if (!open) disconnectApprovalStream()
})

function openVersionHistory() {
  if (!selected.value || busy.value) return
  // 修改人:祝奔；时间：2026-12-24T07:07:34.596Z；修改原因/内容：再次点击版本历史按钮时关闭抽屉；代码来源：AI生成
  if (isDrawerOpenFor('versions')) {
    closeDebugDrawer()
    return
  }
  // 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：重新打开版本历史时先退出上一轮查看态；代码来源：AI生成
  if (viewingRevision.value) backToDraft()
  revisionPage.value = 1
  revisionRows.value = []
  revisionMenuId.value = null
  drawerMode.value = 'versions'
  debugOpen.value = true
  void loadRevisions()
}

async function loadRevisions() {
  if (!selected.value) return
  revisionLoading.value = true
  try {
    const res = await difyWorkflowApi.listRevisions(selected.value.id, {
      page: revisionPage.value,
      size: revisionSize.value,
    })
    revisionRows.value = res.data?.records ?? []
    revisionTotal.value = Number(res.data?.total ?? 0)
  } catch {
    revisionRows.value = []
    revisionTotal.value = 0
    notify(t('difyWorkflow.versionLoadFailed'))
  } finally {
    revisionLoading.value = false
  }
}

function toggleRevisionMenu(revisionId: number) {
  revisionMenuId.value = revisionMenuId.value === revisionId ? null : revisionId
}

async function viewRevision(row: DifyWorkflowRevisionSummary) {
  revisionMenuId.value = null
  try {
    const res = await difyWorkflowApi.getRevision(row.revisionId)
    const graphJson = String(res.data?.graphJson ?? '{}')
    viewingRevision.value = { ...row, graphJson }
    selectedNodeId.value = null
    // 历史版本只回显画布，不改写当前草稿；返回草稿时再按草稿重建。
    const parsed = buildGraph(graphJson)
    nodes.value = parsed.nodes
    edges.value = parsed.edges
  } catch {
    notify(t('difyWorkflow.versionDetailFailed'))
  }
}

function backToDraft() {
  viewingRevision.value = null
  const parsed = buildGraph(draftJson.value)
  nodes.value = parsed.nodes
  edges.value = parsed.edges
}

async function applyRevision(row: DifyWorkflowRevisionSummary) {
  revisionMenuId.value = null
  const confirmed = await mcConfirm({
    title: t('difyWorkflow.versionApply'),
    message: t('difyWorkflow.versionApplyConfirm', { v: `v${row.revision}` }),
  })
  if (!confirmed) return
  busy.value = true
  try {
    const graphJson = viewingRevision.value?.revisionId === row.revisionId
      ? viewingRevision.value.graphJson
      : String((await difyWorkflowApi.getRevision(row.revisionId)).data?.graphJson ?? '{}')
    viewingRevision.value = null
    const parsed = buildGraph(graphJson)
    nodes.value = parsed.nodes
    edges.value = parsed.edges
    draftJson.value = graphJson
    await persistDraft()
    notify(t('difyWorkflow.versionApplySuccess'))
    await reload()
    closeDebugDrawer()
  } catch {
    notify(t('difyWorkflow.errors.saveFailed'))
  } finally {
    busy.value = false
  }
}

async function exportRevisionDsl(row: DifyWorkflowRevisionSummary) {
  revisionMenuId.value = null
  busy.value = true
  try {
    const res = await difyWorkflowApi.exportRevision(row.revisionId)
    const yaml = String(res.data ?? '')
    const blob = new Blob([yaml], { type: 'text/yaml;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `${selected.value?.name || 'dify-workflow'}-v${row.revision}.yml`
    a.click()
    URL.revokeObjectURL(url)
    notify(t('difyWorkflow.exportSuccess'))
  } catch {
    notify(t('difyWorkflow.errors.exportFailed'))
  } finally {
    busy.value = false
  }
}

// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：抽屉关闭时断开 SSE 并清理订阅，避免后台持续接收；代码来源：AI生成
function disconnectDebugStream() {
  debugUnsubscribers.forEach((off) => off())
  debugUnsubscribers = []
  if (debugStream) {
    debugStream.disconnect()
    debugStream = null
  }
}

function closeDebugDrawer() {
  if (viewingRevision.value) backToDraft()
  revisionMenuId.value = null
  debugOpen.value = false
  disconnectDebugStream()
}

watch(debugOpen, (open) => {
  if (!open) {
    // 修改人:祝奔；时间：2026-12-17T05:51:56.921Z；修改原因/内容：点击遮罩等关闭抽屉时若仍停留在运行详情，切回来源视图以解除画布只读，避免节点无法点击打开属性面板；代码来源：AI生成
    if (drawerMode.value === 'detail') {
      drawerMode.value = detailReturnMode.value
    }
    // 修改人:祝奔；时间：2026-12-16T01:46:21.352Z；修改原因/内容：抽屉关闭时若还停留在运行详情，先还原画布再断开调试连接；代码来源：AI生成
    leaveDetailCanvas()
    disconnectDebugStream()
  }
})

// 修改人:祝奔；时间：2026-12-17T04:59:18.895Z；修改原因/内容：构建调试输入时优先沿用上次录入值，仅新增变量取默认值、已删除变量丢弃；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：还原 file 类型变量缓存的绝对路径及文件名；代码来源：AI生成
function buildDebugInputs(): Record<string, any> {
  const cached = selected.value
    ? (debugInputsByWorkflow.value[String(selected.value.id)] ?? {})
    : {}
  const inputs: Record<string, any> = {}
  const names: Record<string, string> = {}
  debugVariables.value.forEach((v) => {
    const name = String(v.variable ?? '')
    if (!name) return
    inputs[name] = Object.prototype.hasOwnProperty.call(cached, name)
      ? cached[name]
      : v.default ?? ''
    // 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：从缓存的绝对路径取出文件名展示，兼容重新打开调试抽屉；代码来源：AI生成
    if (v.type === 'file' && inputs[name]) {
      names[name] = String(inputs[name]).replace(/\\/g, '/').split('/').pop() ?? ''
    }
  })
  debugFileNames.value = names
  debugFileUploading.value = {}
  return inputs
}

// 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：上传调试文件并将服务端绝对路径写入对应开始变量，供下游节点读取；代码来源：AI生成
async function onDebugFileChange(variable: string, event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0] ?? null
  input.value = ''
  if (!file) return
  debugFileUploading.value = { ...debugFileUploading.value, [variable]: true }
  try {
    const res = await difyWorkflowApi.uploadFile(file)
    const path = String(res.data?.path ?? '')
    if (!path) throw new Error(t('difyWorkflow.errors.fileUploadFailed'))
    debugInputs.value = { ...debugInputs.value, [variable]: path }
    debugFileNames.value = { ...debugFileNames.value, [variable]: file.name }
    notify(t('difyWorkflow.debugFileUploaded'))
  } catch {
    notify(t('difyWorkflow.errors.fileUploadFailed'))
  } finally {
    debugFileUploading.value = { ...debugFileUploading.value, [variable]: false }
  }
}

function clearDebugFile(variable: string) {
  debugInputs.value = { ...debugInputs.value, [variable]: '' }
  debugFileNames.value = { ...debugFileNames.value, [variable]: '' }
}

async function openDebug() {
  if (!selected.value || busy.value) return
  // 修改人:祝奔；时间：2026-12-24T07:07:34.596Z；修改原因/内容：再次点击保存调试按钮时关闭抽屉；代码来源：AI生成
  if (isDrawerOpenFor('chat')) {
    closeDebugDrawer()
    return
  }
  busy.value = true
  let phase: 'save' | 'compile' = 'save'
  try {
    await persistDraft()
    phase = 'compile'
    const res = await difyWorkflowApi.compile(selected.value.id)
    const result = res.data as unknown as DifyCompileResult
    diagnostics.value = result?.diagnostics ?? []
    const error = diagnostics.value.find((d) => d.severity === 'ERROR')
    if (error) {
      notify(`${t('difyWorkflow.errors.compileFailed')}: ${error.message}`)
      return
    }

    // 修改人:祝奔；时间：2026-12-17T04:59:18.895Z；修改原因/内容：重新打开调试抽屉时复用上次录入参数，仅新增变量取默认值；代码来源：AI生成
    debugInputs.value = buildDebugInputs()
    // 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：重新打开调试抽屉时回到对话视图；代码来源：AI生成
    debugMessages.value = []
    drawerMode.value = 'chat'
    detailData.value = null
    // 修改人:祝奔；时间：2026-12-14T06:52:32.330Z；修改原因/内容：重新打开调试时清空迭代分组展开状态；代码来源：AI生成
    expandedDetailNodes.value = new Set()
    expandedIterations.value = new Set()
    expandedRounds.value = new Set()
    debugOpen.value = true
  } catch (e) {
    const reason = (e as Error).message
    notify(phase === 'save'
      ? t('difyWorkflow.errors.saveFailed')
      : `${t('difyWorkflow.errors.compileFailed')}: ${reason}`)
  } finally {
    busy.value = false
  }
}

function formatDebugContent(value: any): string {
  if (typeof value === 'string') {
    try { return JSON.stringify(JSON.parse(value), null, 2) } catch { return value }
  }
  return JSON.stringify(value ?? {}, null, 2)
}

// 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：运行详情格式化、耗时展示与详情抽屉切换；代码来源：AI生成
function formatDuration(ms?: number | null): string {
  if (ms == null || !Number.isFinite(Number(ms))) return '—'
  const value = Number(ms)
  return value < 1000 ? `${Math.round(value)} ms` : `${(value / 1000).toFixed(2)} s`
}

function formatTraceJson(value?: string | null): string {
  if (value == null || String(value).trim() === '') return '—'
  return formatDebugContent(value)
}

// 修改人:祝奔；时间：2026-12-24T06:32:42.085Z；修改原因/内容：运行详情入参剔除提示词明细，单独按角色展示系统/用户提示词；代码来源：AI生成
function parsePromptMessages(value?: string | null): Array<{ role: string; text: string }> {
  if (!value) return []
  try {
    const parsed = JSON.parse(value)
    const list = parsed?.prompt_messages
    if (!Array.isArray(list)) return []
    return list
      .filter((m: any) => m && typeof m.text === 'string')
      .map((m: any) => ({ role: String(m.role ?? 'user'), text: String(m.text) }))
  } catch {
    return []
  }
}

function formatInputTraceJson(value?: string | null): string {
  if (value == null || String(value).trim() === '') return '—'
  try {
    const parsed = JSON.parse(value)
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed) && 'prompt_messages' in parsed) {
      const { prompt_messages: _prompts, ...rest } = parsed
      return formatDebugContent(rest)
    }
  } catch {
    // 非 JSON 文本直接按原样展示
  }
  return formatDebugContent(value)
}

function promptSectionsOf(value?: string | null): Array<{ role: string; label: string; text: string }> {
  const messages = parsePromptMessages(value)
  if (!messages.length) return []
  const labels: Record<string, string> = {
    system: t('difyWorkflow.systemPrompt'),
    user: t('difyWorkflow.userPrompt'),
    assistant: t('difyWorkflow.assistantPrompt'),
  }
  const grouped = new Map<string, string[]>()
  messages.forEach((m) => {
    const texts = grouped.get(m.role) ?? []
    texts.push(m.text)
    grouped.set(m.role, texts)
  })
  return Array.from(grouped.entries()).map(([role, texts]) => ({
    role,
    label: labels[role] ?? role,
    text: texts.join('\n\n'),
  }))
}

function nodeTitle(nodeId: string): string {
  const node = nodes.value.find((n) => String(n.id) === String(nodeId))
  return String(node?.data?.title ?? node?.data?.raw?.data?.title ?? nodeId)
}

function detailStatusText(status: string): string {
  const marks: Record<string, string> = {
    SUCCEEDED: '✓', COMPLETED: '✓', FAILED: '!', EXCEPTION: '!', SKIPPED: '–', RUNNING: '…',
  }
  return marks[status] ?? '?'
}

function detailStatusClass(status: string): string {
  if (status === 'SUCCEEDED' || status === 'COMPLETED') return 'ok'
  if (status === 'FAILED') return 'error'
  if (status === 'EXCEPTION') return 'warning'
  if (status === 'SKIPPED') return 'muted'
  return 'running'
}

// 修改人:祝奔；时间：2026-12-14T06:52:32.330Z；修改原因/内容：运行详情按迭代容器与轮次构建分组行模型，使迭代子节点可分轮查看；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T07:10:05.098Z；修改原因/内容：分组行增加 hidden 标记，由迭代容器/轮次展开状态驱动显隐；代码来源：AI生成
interface DetailRow {
  key: string
  kind: 'node' | 'iteration' | 'round' | 'child'
  depth: number
  exec?: DifyNodeExecution
  iterationNodeId?: string
  index?: number
  children?: DifyNodeExecution[]
  status?: string
  elapsedMs?: number | null
  hidden?: boolean
}

function isFailedStatus(status?: string | null): boolean {
  return status === 'FAILED' || status === 'EXCEPTION'
}

function detailRowTitle(row: DetailRow): string {
  const nodeId = String(row.exec?.nodeId ?? '')
  return nodeId === '__orphan__' ? t('difyWorkflow.iterationUnknown') : nodeTitle(nodeId)
}

function parentIterationOf(nodeId: string): string {
  const node = nodes.value.find((n) => String(n.id) === String(nodeId))
  return String(node?.data?.raw?.parentId ?? node?.parentNode ?? '') || '__orphan__'
}

function aggregateExecutionStatus(children: DifyNodeExecution[]): string {
  if (!children.length) return 'SKIPPED'
  if (children.some((c) => isFailedStatus(c.status))) return 'FAILED'
  if (children.some((c) => c.status === 'SKIPPED')) return 'SKIPPED'
  if (children.every((c) => c.status === 'SUCCEEDED' || c.status === 'COMPLETED')) return 'SUCCEEDED'
  return 'RUNNING'
}

function aggregateExecutionElapsed(children: DifyNodeExecution[], parallel: boolean): number | null {
  const values = children.map((c) => Number(c.elapsedMs)).filter((v) => Number.isFinite(v))
  if (!values.length) return null
  return parallel ? Math.max(...values) : values.reduce((sum, v) => sum + v, 0)
}

function isParallelIteration(containerId: string): boolean {
  if (containerId === '__orphan__') return false
  const node = nodes.value.find((n) => String(n.id) === String(containerId))
  return Boolean(node?.data?.raw?.data?.is_parallel)
}

const detailRows = computed<DetailRow[]>(() => {
  const executions = detailData.value?.executions ?? []
  if (!executions.length) return []
  const indexOf = new Map<DifyNodeExecution, number>()
  executions.forEach((exec, idx) => indexOf.set(exec, idx))

  const groupBuckets = new Map<string, DifyNodeExecution[]>()
  const topLevel: DifyNodeExecution[] = []
  executions.forEach((exec) => {
    if (exec.iterationIndex == null) {
      topLevel.push(exec)
      return
    }
    const key = `${parentIterationOf(String(exec.nodeId))}#${exec.iterationIndex}`
    if (!groupBuckets.has(key)) groupBuckets.set(key, [])
    groupBuckets.get(key)!.push(exec)
  })

  const roundsByIteration = new Map<string, string[]>()
  groupBuckets.forEach((_, key) => {
    const separator = key.lastIndexOf('#')
    const containerId = key.slice(0, separator)
    if (!roundsByIteration.has(containerId)) roundsByIteration.set(containerId, [])
    roundsByIteration.get(containerId)!.push(key)
  })

  const rows: DetailRow[] = []
  const appendRounds = (containerId: string, groupKeys: string[]) => {
    const sorted = [...groupKeys].sort(
      (a, b) => Number(a.slice(a.lastIndexOf('#') + 1)) - Number(b.slice(b.lastIndexOf('#') + 1)),
    )
    sorted.forEach((groupKey) => {
      const children = groupBuckets.get(groupKey) ?? []
      const index = Number(groupKey.slice(groupKey.lastIndexOf('#') + 1))
      const roundKey = `${containerId}#${index}`
      // 修改人:祝奔；时间：2026-12-14T07:10:05.098Z；修改原因/内容：读取展开集合计算行显隐，使容器与轮次均可点击收起；代码来源：AI生成
      const iterationExpanded = expandedIterations.value.has(containerId)
      const roundExpanded = expandedRounds.value.has(roundKey)
      rows.push({
        key: `round-${roundKey}`,
        kind: 'round',
        depth: 1,
        iterationNodeId: containerId,
        index,
        children,
        status: aggregateExecutionStatus(children),
        elapsedMs: aggregateExecutionElapsed(children, isParallelIteration(containerId)),
        hidden: !iterationExpanded,
      })
      children.forEach((child) => {
        rows.push({
          key: `${String(child.nodeId)}-${indexOf.get(child)}`,
          kind: 'child',
          depth: 2,
          exec: child,
          hidden: !iterationExpanded || !roundExpanded,
        })
      })
    })
  }

  topLevel.forEach((exec) => {
    const isIteration = exec.nodeType === 'iteration'
    const containerId = String(exec.nodeId)
    rows.push({
      key: `${containerId}-${indexOf.get(exec)}`,
      kind: isIteration ? 'iteration' : 'node',
      depth: 0,
      exec,
    })
    if (!isIteration) return
    appendRounds(containerId, roundsByIteration.get(containerId) ?? [])
    roundsByIteration.delete(containerId)
  })

  roundsByIteration.forEach((groupKeys, containerId) => {
    // 容器执行缺失时仍展示分组，避免历史运行/异常场景丢失子节点记录。
    rows.push({
      key: `synthetic-${containerId}`,
      kind: 'iteration',
      depth: 0,
      exec: {
        id: '-1',
        runId: detailData.value?.runId ?? '',
        nodeId: containerId,
        nodeType: 'iteration',
        status: aggregateExecutionStatus(groupKeys.flatMap((key) => groupBuckets.get(key) ?? [])),
      },
    })
    appendRounds(containerId, groupKeys)
  })

  return rows
})

function isRowExpanded(row: DetailRow): boolean {
  if (row.kind === 'iteration') return expandedIterations.value.has(String(row.exec?.nodeId ?? ''))
  return expandedDetailNodes.value.has(row.key)
}

function toggleDetailRow(row: DetailRow) {
  if (row.kind === 'iteration') {
    toggleDetailIteration(String(row.exec?.nodeId ?? ''))
    return
  }
  toggleDetailNode(row.key)
}

function toggleDetailIteration(containerId: string) {
  if (!containerId) return
  const next = new Set(expandedIterations.value)
  if (next.has(containerId)) next.delete(containerId)
  else next.add(containerId)
  expandedIterations.value = next
}

function toggleDetailRound(containerId: string, index: number) {
  if (!containerId) return
  const key = `${containerId}#${index}`
  const next = new Set(expandedRounds.value)
  if (next.has(key)) next.delete(key)
  else next.add(key)
  expandedRounds.value = next
}

// 修改人:祝奔；时间：2026-12-14T06:52:32.330Z；修改原因/内容：打开运行详情时自动展开失败轮次与失败子节点；代码来源：AI生成
function openRunDetails(meta?: DebugMessageMeta) {
  if (!meta) return
  detailData.value = meta
  // 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：从调试对话打开详情时记录返回来源；代码来源：AI生成
  detailReturnMode.value = 'chat'
  drawerMode.value = 'detail'
  const expanded = new Set<string>()
  const expandedIter = new Set<string>()
  const expandedRound = new Set<string>()
  meta.executions.forEach((exec, idx) => {
    const failed = isFailedStatus(exec.status)
    if (failed) expanded.add(`${exec.nodeId}-${idx}`)
    if (exec.iterationIndex == null) return
    const containerId = parentIterationOf(String(exec.nodeId))
    expandedIter.add(containerId)
    if (failed) expandedRound.add(`${containerId}#${exec.iterationIndex}`)
  })
  // 容器自身失败时展开分组，并把失败轮次展开便于定位原因。
  meta.executions.forEach((exec) => {
    if (exec.nodeType !== 'iteration' || exec.iterationIndex != null) return
    const containerId = String(exec.nodeId)
    const children = meta.executions.filter(
      (child) => child.iterationIndex != null && parentIterationOf(String(child.nodeId)) === containerId,
    )
    if (!isFailedStatus(exec.status) && !children.some((child) => isFailedStatus(child.status))) return
    expandedIter.add(containerId)
    children.filter((child) => isFailedStatus(child.status)).forEach((child) => {
      expandedRound.add(`${containerId}#${child.iterationIndex}`)
    })
  })
  expandedDetailNodes.value = expanded
  expandedIterations.value = expandedIter
  expandedRounds.value = expandedRound
}

function toggleDetailNode(key: string) {
  const next = new Set(expandedDetailNodes.value)
  if (next.has(key)) next.delete(key)
  else next.add(key)
  expandedDetailNodes.value = next
}

// 修改人:祝奔；时间：2026-12-14T06:10:42.000Z；修改原因/内容：显式同步运行状态到 VueFlow 内部 store，避免仅依赖数组监听时序；代码来源：AI生成
function syncNodeStatusToFlow() {
  nodes.value.forEach((node) => {
    flowRef.value?.updateNodeData?.(String(node.id), { runStatus: node.data?.runStatus ?? undefined })
  })
}

// 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：调试期间把节点标为运行中、连线标为蓝色脉冲；代码来源：AI生成
// 修改人:祝奔；时间：2026-12-14T06:10:42.000Z；修改原因/内容：VueFlow 只监听 nodes/edges 数组引用与长度，改为替换数组以触发内部 store 更新；代码来源：AI生成
function markDebugRunning() {
  nodes.value = nodes.value.map((node) => ({ ...node, data: { ...node.data, runStatus: 'RUNNING' } }))
  edges.value = edges.value.map((edge) => ({
    ...edge,
    style: { stroke: '#3b82f6', strokeWidth: 2 },
    animated: true,
  }))
  syncNodeStatusToFlow()
  hasRunTrace.value = true
}

/** 按节点状态给画布着色：成功绿、失败红、跳过灰；连线由两端节点状态推导。 */
function applyRunTrace(executions: DifyNodeExecution[], failedNodeId?: string | null) {
  const statusById = new Map<string, string>()
  // 修改人:祝奔；时间：2026-12-14T06:52:32.330Z；修改原因/内容：迭代子节点多次执行时按失败优先聚合状态，避免画布被最后一次成功覆盖；代码来源：AI生成
  const statusRank: Record<string, number> = { SUCCEEDED: 0, COMPLETED: 0, SKIPPED: 1, RUNNING: 2, EXCEPTION: 3, FAILED: 4 }
  executions.forEach((exec) => {
    if (!exec.status) return
    const nodeId = String(exec.nodeId)
    const previous = statusById.get(nodeId)
    if (!previous || (statusRank[exec.status] ?? 0) > (statusRank[previous] ?? 0)) {
      statusById.set(nodeId, exec.status)
    }
  })
  // 修改人:祝奔；时间：2026-12-14T06:10:42.000Z；修改原因/内容：用新数组回写节点与连线状态，确保 VueFlow 内部 store 同步；代码来源：AI生成
  nodes.value = nodes.value.map((node) => {
    const id = String(node.id)
    const status = statusById.get(id) ?? (failedNodeId != null && id === String(failedNodeId) ? 'FAILED' : undefined)
    const data = { ...node.data }
    if (status) data.runStatus = status
    else delete data.runStatus
    return { ...node, data }
  })
  edges.value = edges.value.map((edge) => {
    const sourceStatus = statusById.get(String(edge.source)) ?? ''
    const targetStatus = statusById.get(String(edge.target)) ?? ''
    let stroke = 'var(--mc-border)'
    let strokeWidth = 2
    let animated = false
    if (sourceStatus === 'FAILED' || targetStatus === 'FAILED' || targetStatus === 'EXCEPTION') {
      stroke = '#ef4444'
      strokeWidth = 3
    } else if (sourceStatus === 'SUCCEEDED' && targetStatus === 'SUCCEEDED') {
      stroke = '#22c55e'
      strokeWidth = 3
      animated = true
    } else if (sourceStatus === 'SKIPPED' || targetStatus === 'SKIPPED') {
      stroke = 'var(--mc-border-light)'
      strokeWidth = 1.5
    }
    return { ...edge, style: { stroke, strokeWidth }, animated }
  })
  syncNodeStatusToFlow()
  hasRunTrace.value = true
}

// 修改人:祝奔；时间：2026-12-16T01:46:21.352Z；修改原因/内容：运行详情进入时以草稿图为布局底稿，仅渲染本次运行实际执行到的节点流程并按轨迹着色；代码来源：AI生成
function renderDetailFlow(executions: DifyNodeExecution[]) {
  const statusById = new Map<string, string>()
  const statusRank: Record<string, number> = { SUCCEEDED: 0, COMPLETED: 0, SKIPPED: 1, RUNNING: 2, EXCEPTION: 3, FAILED: 4 }
  executions.forEach((exec) => {
    if (!exec.status) return
    const nodeId = String(exec.nodeId)
    const previous = statusById.get(nodeId)
    if (!previous || (statusRank[exec.status] ?? 0) > (statusRank[previous] ?? 0)) statusById.set(nodeId, exec.status)
  })
  if (!statusById.size) {
    nodes.value = []
    edges.value = []
    return
  }
  const base = buildGraph(viewingRevision.value?.graphJson ?? draftJson.value)
  const keptIds = new Set(base.nodes.filter((n) => statusById.has(String(n.id))).map((n) => String(n.id)))
  const detailNodes = base.nodes.filter((n) => keptIds.has(String(n.id))).map((n) => {
    const parentId = String((n as any).parentNode ?? '')
    const node: any = {
      ...n,
      draggable: false,
      selectable: false,
      data: { ...n.data, runStatus: statusById.get(String(n.id)) },
    }
    // 运行后草稿可能已调整，父容器未参与本次执行时把子节点提升为根节点，避免悬空父子关系。
    if (node.parentNode && !keptIds.has(parentId)) {
      delete node.parentNode
      delete node.extent
    }
    return node
  })
  // 草稿中已不存在的执行节点补占位，保证历史运行的完整流程仍可查看。
  statusById.forEach((status, id) => {
    if (keptIds.has(id)) return
    detailNodes.push({
      id,
      type: 'dify',
      position: { x: 320 + keptIds.size * 260, y: 200 + detailNodes.length * 20 },
      draggable: false,
      selectable: false,
      data: {
        nodeId: id,
        title: id,
        nodeType: 'unknown',
        branchHandles: [],
        raw: { id, data: { type: 'unknown', title: id } },
        runStatus: status,
      },
      sourcePosition: Position.Right,
      targetPosition: Position.Left,
    } as any)
    keptIds.add(id)
  })
  const isFailed = (status: string) => status === 'FAILED' || status === 'EXCEPTION'
  const detailEdges = base.edges
    .filter((e) => keptIds.has(String(e.source)) && keptIds.has(String(e.target)))
    .map((e) => {
      const sourceStatus = statusById.get(String(e.source)) ?? ''
      const targetStatus = statusById.get(String(e.target)) ?? ''
      let stroke = 'var(--mc-border)'
      let strokeWidth = 2
      let animated = false
      if (isFailed(sourceStatus) || isFailed(targetStatus)) {
        stroke = '#ef4444'
        strokeWidth = 3
      } else if (sourceStatus === 'SUCCEEDED' && targetStatus === 'SUCCEEDED') {
        stroke = '#22c55e'
        strokeWidth = 3
        animated = true
      } else if (sourceStatus === 'SKIPPED' || targetStatus === 'SKIPPED') {
        stroke = 'var(--mc-border-light)'
        strokeWidth = 1.5
      }
      return { ...e, style: { stroke, strokeWidth }, animated }
    })
  nodes.value = detailNodes
  edges.value = detailEdges
  hasRunTrace.value = true
  syncNodeStatusToFlow()
}

// 修改人:祝奔；时间：2026-12-16T01:46:21.352Z；修改原因/内容：进入/退出运行详情时切换画布，退出时把节点、连线、选中项与运行状态一并还原；代码来源：AI生成
function enterDetailCanvas() {
  if (detailCanvasBackup.value) return
  detailCanvasBackup.value = {
    nodes: nodes.value.map((node) => ({ ...node, data: { ...node.data } })),
    edges: edges.value.map((edge) => ({ ...edge })),
    selectedNodeId: selectedNodeId.value,
    hasRunTrace: hasRunTrace.value,
  }
  selectedNodeId.value = null
  renderDetailFlow(detailData.value?.executions ?? [])
}

function leaveDetailCanvas() {
  const backup = detailCanvasBackup.value
  if (!backup) return
  detailCanvasBackup.value = null
  nodes.value = backup.nodes
  edges.value = backup.edges
  selectedNodeId.value = backup.selectedNodeId
  hasRunTrace.value = backup.hasRunTrace
  syncNodeStatusToFlow()
}

watch(drawerMode, (mode, previous) => {
  if (mode === 'detail' && previous !== 'detail') enterDetailCanvas()
  else if (previous === 'detail' && mode !== 'detail') leaveDetailCanvas()
})

function clearRunTrace() {
  // 修改人:祝奔；时间：2026-12-14T06:10:42.000Z；修改原因/内容：清除标记时同样替换数组，避免残留运行状态；代码来源：AI生成
  nodes.value = nodes.value.map((node) => {
    const data = { ...node.data }
    delete data.runStatus
    return { ...node, data }
  })
  edges.value = edges.value.map((edge) => ({
    ...edge,
    style: { stroke: 'var(--mc-border)', strokeWidth: 2 },
    animated: false,
  }))
  syncNodeStatusToFlow()
  hasRunTrace.value = false
}

// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：收到节点事件时即时着色单个节点，done 到达后由 applyRunTrace 按真实轨迹覆盖；代码来源：AI生成
function setNodeRunStatus(nodeId: string, status: string) {
  nodes.value = nodes.value.map((node) => String(node.id) === String(nodeId)
    ? { ...node, data: { ...node.data, runStatus: status } }
    : node)
  flowRef.value?.updateNodeData?.(String(nodeId), { runStatus: status })
  hasRunTrace.value = true
}

// 修改人:祝奔；时间：2026-12-14T13:39:11.719Z；修改原因/内容：调试发送改为事件驱动：stream_started 建占位消息，增量追加正文/思考，节点事件即时着色，done 落最终轨迹与详情；代码来源：AI生成
async function sendDebug() {
  if (!selected.value || debugRunning.value) return
  disconnectDebugStream()
  // 修改人:祝奔；时间：2026-12-15T00:55:27.000Z；修改原因/内容：每轮运行重置 runId 与停止中标记；代码来源：AI生成
  debugRunId.value = ''
  debugStopping.value = false
  const workflowId = selected.value.id
  const inputs = { ...debugInputs.value }
  debugMessages.value.push({ role: 'user', content: formatDebugContent(inputs) })
  const placeholder: DebugMessage = { role: 'assistant', content: '' }
  debugMessages.value.push(placeholder)
  let content = ''
  let thinking = ''
  debugRunning.value = true
  markDebugRunning()

  const stream = createDifyDebugStream(workflowId)
  debugStream = stream
  const on = (event: Parameters<typeof stream.on>[0], handler: (data: any) => void) => {
    debugUnsubscribers.push(stream.on(event, handler))
  }

  on('stream_started', (data) => {
    // 修改人:祝奔；时间：2026-12-15T00:55:27.000Z；修改原因/内容：runId 为雪花 ID，后端序列化为字符串，禁止 Number() 强转以免精度丢失；代码来源：AI生成
    debugRunId.value = data?.runId == null ? '' : String(data.runId)
    placeholder.meta = { runId: debugRunId.value, state: 'RUNNING', executions: [] }
  })
  on('node_start', (data) => {
    if (data?.nodeId) setNodeRunStatus(String(data.nodeId), 'RUNNING')
  })
  on('node_complete', (data) => {
    if (data?.nodeId) setNodeRunStatus(String(data.nodeId), String(data.status ?? 'SUCCEEDED'))
  })
  // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：收到人工审批待办事件时提示用户前往审批入口；代码来源：AI生成
  on('approval_required', () => {
    notify(t('difyWorkflow.approvalRequired'))
  })
  on('content_delta', (data) => {
    const delta = typeof data?.delta === 'string' ? data.delta : ''
    if (!delta) return
    content += delta
    placeholder.content = content
  })
  on('thinking_delta', (data) => {
    const delta = typeof data?.delta === 'string' ? data.delta : ''
    if (!delta) return
    thinking += delta
    placeholder.thinking = thinking
  })
  on('done', (data) => {
    const executions: DifyNodeExecution[] = data?.nodeExecutions ?? []
    const meta: DebugMessageMeta = {
      // 修改人:祝奔；时间：2026-12-15T00:55:27.000Z；修改原因/内容：runId 保持字符串，避免 Number() 截断雪花 ID；代码来源：AI生成
      runId: data?.runId == null ? debugRunId.value : String(data.runId),
      state: String(data?.state ?? 'COMPLETED'),
      elapsedMs: data?.elapsedMs ?? null,
      failedNodeId: data?.failedNodeId ?? null,
      executions,
    }
    placeholder.meta = meta
    // 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：WAITING_APPROVAL 终态展示待审批提示而非空输出；代码来源：AI生成
    placeholder.content = meta.state === 'WAITING_APPROVAL'
      ? t('difyWorkflow.waitingApprovalHint')
      : meta.state === 'FAILED'
        ? `${t('difyWorkflow.debugFailed')}: ${data?.errorMessage ?? ''}`
        : formatDebugContent(data?.outputJson ?? content)
    // 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：运行返回后按真实节点状态着色并保存详情数据；代码来源：AI生成
    applyRunTrace(executions, meta.failedNodeId)
    debugRunning.value = false
    debugStopping.value = false
  })
  on('error', (data) => {
    clearRunTrace()
    placeholder.content = `${t('difyWorkflow.debugFailed')}: ${data?.message ?? ''}`
    debugRunning.value = false
    debugStopping.value = false
  })

  try {
    await stream.connect({ inputsJson: JSON.stringify(inputs) })
  } catch (e) {
    clearRunTrace()
    placeholder.content = `${t('difyWorkflow.debugFailed')}: ${(e as Error).message}`
  } finally {
    debugRunning.value = false
    debugStopping.value = false
    disconnectDebugStream()
  }
}

// 修改人:祝奔；时间：2026-12-15T00:55:27.000Z；修改原因/内容：新增停止调试运行，按 stream_started 的 runId 调用后端 stopRun 协作式中止；代码来源：AI生成
async function stopDebug() {
  const runId = debugRunId.value
  if (!runId || debugStopping.value) return
  debugStopping.value = true
  try {
    await difyWorkflowApi.stopRun(runId)
  } catch {
    // 停止请求失败时恢复按钮，允许重试
    debugStopping.value = false
    notify(t('difyWorkflow.debugStopFailed'))
  }
}

async function exportDsl() {
  if (!selected.value) return
  busy.value = true
  try {
    await saveDraft()
    const res = await difyWorkflowApi.exportDsl(selected.value.id)
    const yaml = String(res.data ?? '')
    const blob = new Blob([yaml], { type: 'text/yaml;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `${selected.value.name || 'dify-workflow'}.yml`
    a.click()
    URL.revokeObjectURL(url)
    notify(t('difyWorkflow.exportSuccess'))
  } catch {
    notify(t('difyWorkflow.errors.exportFailed'))
  } finally {
    busy.value = false
  }
}

function onNodeClick(event: any) {
  // 修改人:祝奔；时间：2026-12-16T01:46:21.352Z；修改原因/内容：运行详情渲染的是临时流程，禁止选中节点进入可编辑属性面板；代码来源：AI生成
  if (canvasReadonly.value) return
  selectedNodeId.value = event.node.id
}

function onPaneClick() {
  selectedNodeId.value = null
}

function onNodeDragStop(event: any) {
  if (canvasReadonly.value) return
  const node = event.node as Node<DifyNodeData>
  const target = nodes.value.find((n) => n.id === node.id)
  if (target) target.position = { ...node.position }
  draftJson.value = graphToJson(nodes.value, edges.value, draftJson.value)
}

function onConnect(connection: Connection) {
  if (canvasReadonly.value) return
  draftJson.value = connectNodes(draftJson.value, connection)
}

// 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：顶部添加节点下拉已移除，新增节点统一通过画布右键菜单，清理对应处理函数；代码来源：AI生成

function confirmAddChildNode(nodeType: string) {
  const target = childNodeTarget.value
  childNodeModalOpen.value = false
  childNodeTarget.value = null
  if (!target) return
  const parent = nodes.value.find((n) => String(n.id) === String(target.iterationId))
  const start = nodes.value.find((n) => String(n.id) === String(target.startNodeId))
  if (!parent || !start) return
  const siblings = nodes.value.filter((n) => String(n.data?.raw?.parentId ?? n.parentNode ?? '') === String(target.iterationId)
    && String(n.id) !== String(target.startNodeId))
  const anchor = siblings.length ? siblings[siblings.length - 1] : start
  const anchorWidth = Number.parseInt(String(anchor.style?.width ?? anchor.data?.raw?.width ?? ''), 10) || 240
  const position = { x: Math.round(anchor.position.x + anchorWidth + 60), y: Math.round(anchor.position.y) }
  const parentWidth = Number.parseInt(String(parent.style?.width ?? parent.data?.raw?.width ?? ''), 10) || 480
  const branches = anchor.data?.branchHandles ?? []
  draftJson.value = addIterationChildToGraph(draftJson.value, nodeType, {
    parentId: target.iterationId,
    position,
    sourceId: String(anchor.id),
    sourceHandle: branches.length ? String(branches[0]) : 'source',
    parentWidth: Math.max(parentWidth, position.x + 300),
  })
}

function applyNodeMeta() {
  if (canvasReadonly.value || !selectedNodeId.value) return
  const node = nodes.value.find((n) => n.id === selectedNodeId.value)
  const data = node?.data
  if (!node || !data) return
  node.data = {
    nodeId: data.nodeId ?? node.id,
    title: selectedNodeTitle.value,
    nodeType: data.nodeType ?? 'unknown',
    branchHandles: data.branchHandles ?? [],
    raw: { ...data.raw, data: { ...(data.raw.data ?? {}), title: selectedNodeTitle.value } },
  }
  draftJson.value = graphToJson(nodes.value, edges.value, draftJson.value)
}

// 修改人:祝奔；时间：2026-12-14T09:32:41.000Z；修改原因/内容：历史版本节点属性只读，禁止打开变量编辑弹框；代码来源：AI生成
function openAddVariable() {
  if (canvasReadonly.value) return
  editingVariableIndex.value = null
  variableTargetNodeId.value = selectedNodeId.value
  variableForm.value = { label: '', variable: '', type: 'string', required: true }
  variableModalOpen.value = true
}

function openEditVariable(index: number) {
  if (canvasReadonly.value) return
  const variable = startVariables.value[index]
  if (!variable) return
  editingVariableIndex.value = index
  variableTargetNodeId.value = selectedNodeId.value
  variableForm.value = {
    label: String(variable.label ?? ''),
    variable: String(variable.variable ?? ''),
    // 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：编辑开始变量时保留 file 类型，避免被折叠为字符串；代码来源：AI生成
    type: variable.type === 'number' ? 'number' : variable.type === 'file' ? 'file' : 'string',
    required: Boolean(variable.required),
  }
  variableModalOpen.value = true
}

function getByPath(obj: Record<string, any>, path: string): any {
  return path.split('.').reduce<any>((cur, key) => (cur == null ? undefined : cur[key]), obj)
}

function setByPath(obj: Record<string, any>, path: string, value: any) {
  const keys = path.split('.')
  let cur: any = obj
  keys.slice(0, -1).forEach((key) => {
    if (!cur[key] || typeof cur[key] !== 'object') cur[key] = {}
    cur = cur[key]
  })
  cur[keys[keys.length - 1]] = value
}

function writeNodeData(data: Record<string, any>) {
  if (canvasReadonly.value || !selectedNodeId.value) return
  const node = nodes.value.find((n) => n.id === selectedNodeId.value)
  const current = node?.data
  if (!node || !current) return
  node.data = { ...current, raw: { ...current.raw, data } }
  draftJson.value = graphToJson(nodes.value, edges.value, draftJson.value)
}

function variablesOfNode(nodeId: string): Array<Record<string, any>> {
  const node = nodes.value.find((n) => String(n.id) === String(nodeId))
  const variables = node?.data?.raw?.data?.variables
  return Array.isArray(variables) ? variables.map((v) => ({ ...v })) : []
}

function writeStartVariables(variables: Array<Record<string, any>>, nodeId?: string | null) {
  if (canvasReadonly.value) return
  const targetId = nodeId ?? selectedNodeId.value
  if (!targetId) return
  const node = nodes.value.find((n) => String(n.id) === String(targetId))
  const current = node?.data
  if (!node || !current) return
  node.data = {
    ...current,
    raw: { ...current.raw, data: { ...(current.raw.data ?? {}), variables } },
  }
  draftJson.value = graphToJson(nodes.value, edges.value, draftJson.value)
}

function fieldValue(field: NodeField): any {
  const value = getByPath(rawNodeData(), field.path)
  return value === undefined || value === null ? '' : value
}

function fieldJsonValue(field: NodeField): string {
  return JSON.stringify(getByPath(rawNodeData(), field.path) ?? [], null, 2)
}

function modelSelectValue(): string {
  const model = getByPath(rawNodeData(), 'model') ?? {}
  return JSON.stringify([String(model.provider ?? ''), String(model.name ?? '')])
}

function onAgentSelect(event: Event) {
  const value = (event.target as HTMLSelectElement).value
  const expert = expertOptions.value.find((o) => String(o.id) === value)
  if (!expert) return
  const data = { ...rawNodeData() }
  setByPath(data, 'agent_id', expert.id)
  setByPath(data, 'agent_name', expert.name)
  writeNodeData(data)
}

// 修改人:祝奔；时间：2026-12-15T04:05:00.000Z；修改原因/内容：审批人单选写入用户名（与后端按 username 鉴权对齐），清空表示任意成员可审批；代码来源：AI生成
function onApproverSelect(field: NodeField, selected: string | number | null) {
  const data = { ...rawNodeData() }
  const username = selected == null || selected === '' ? '' : String(selected)
  setByPath(data, field.path, username)
  writeNodeData(data)
}

function onModelSelect(event: Event) {
  try {
    const [provider, name] = JSON.parse((event.target as HTMLSelectElement).value) as string[]
    if (!provider || !name) return
    const data = { ...rawNodeData() }
    setByPath(data, 'model.provider', provider)
    setByPath(data, 'model.name', name)
    writeNodeData(data)
  } catch {
    // 非法选项直接忽略，保持原模型不变
  }
}

function onFieldInput(field: NodeField, event: Event) {
  const el = event.target as HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement
  let value: any = field.type === 'boolean' ? (el as HTMLInputElement).checked : el.value
  if (field.type === 'number') value = value === '' ? undefined : Number(value)
  const data = { ...rawNodeData() }
  setByPath(data, field.path, value)
  writeNodeData(data)
}

function onJsonFieldChange(field: NodeField, event: Event) {
  const text = (event.target as HTMLTextAreaElement).value
  try {
    const parsed = JSON.parse(text)
    const data = { ...rawNodeData() }
    setByPath(data, field.path, parsed)
    writeNodeData(data)
  } catch {
    notify(t('difyWorkflow.errors.invalidJson'))
  }
}

function onNodeDescriptionChange(event: Event) {
  writeNodeData({ ...rawNodeData(), desc: (event.target as HTMLTextAreaElement).value })
}

function updatePrompt(index: number, key: 'role' | 'text', event: Event) {
  const prompts = promptItems.value.map((p) => ({ ...p }))
  if (!prompts[index]) prompts[index] = { role: 'user', text: '' }
  prompts[index][key] = (event.target as HTMLSelectElement | HTMLTextAreaElement).value
  writeNodeData({ ...rawNodeData(), prompt_template: prompts })
}

function openPromptMenu(index: number) {
  promptMenuIndex.value = promptMenuIndex.value === index ? null : index
  promptSearch.value = ''
}

// 修改人:祝奔；时间：2026-12-18T00:00:00.000Z；修改原因/内容：变量按节点名称生成引用并插入到提示词光标位置；代码来源：AI生成
function insertPromptVariable(index: number, option: SelectorOption) {
  const prompts = promptItems.value.map((p) => ({ ...p }))
  if (!prompts[index]) prompts[index] = { role: 'user', text: '' }
  const reference = `{{#${option.nodeTitle}.${option.field}#}}`
  const current = String(prompts[index].text ?? '')
  const cursor = promptCursor?.index === index ? promptCursor : null
  const start = cursor ? Math.min(cursor.start, current.length) : current.length
  const end = cursor ? Math.min(cursor.end, current.length) : current.length
  prompts[index].text = `${current.slice(0, start)}${reference}${current.slice(end)}`
  writeNodeData({ ...rawNodeData(), prompt_template: prompts })
  promptMenuIndex.value = null
  promptSearch.value = ''
  if (cursor) {
    const caret = start + reference.length
    const el = cursor.el
    void nextTick(() => {
      el.focus()
      el.setSelectionRange(caret, caret)
    })
  }
  promptCursor = null
}

function openAnswerVarMenu() {
  answerVarMenuOpen.value = !answerVarMenuOpen.value
  answerVarSearch.value = ''
}

function insertAnswerVariable(field: NodeField, option: SelectorOption) {
  const reference = `{{#${option.nodeId}.${option.field}#}}`
  const current = String(fieldValue(field) ?? '')
  const data = { ...rawNodeData() }
  setByPath(data, field.path, current ? `${current}${reference}` : reference)
  writeNodeData(data)
  answerVarMenuOpen.value = false
  answerVarSearch.value = ''
}

function openPickMenu(field: NodeField) {
  pickField.value = field
  pickMenuOpen.value = !pickMenuOpen.value
  pickSearch.value = ''
}

function choosePickOption(option: SelectorOption) {
  const field = pickField.value
  if (!field) return
  const data = { ...rawNodeData() }
  setByPath(data, field.path, [...option.value])
  writeNodeData(data)
  pickMenuOpen.value = false
  pickField.value = null
}

function addPrompt() {
  const prompts = promptItems.value.map((p) => ({ ...p }))
  prompts.push({ role: 'user', text: '' })
  writeNodeData({ ...rawNodeData(), prompt_template: prompts })
}

function removePrompt(index: number) {
  const prompts = promptItems.value.map((p) => ({ ...p }))
  prompts.splice(index, 1)
  writeNodeData({ ...rawNodeData(), prompt_template: prompts })
}

function saveVariable() {
  const label = variableForm.value.label.trim()
  const name = variableForm.value.variable.trim()
  if (!label || !name) {
    notify(t('difyWorkflow.errors.invalidVariable'))
    return
  }
  const targetId = variableTargetNodeId.value
  const variables = targetId && targetId !== selectedNodeId.value
    ? variablesOfNode(targetId)
    : startVariables.value.map((v) => ({ ...v }))
  const index = editingVariableIndex.value
  const original = index === null ? null : variables[index]
  const next = {
    label,
    variable: name,
    type: variableForm.value.type,
    required: variableForm.value.required,
  }
  if (index === null) {
    variables.push({
      ...next,
      hint: '',
      default: '',
      options: [],
      placeholder: '',
      // 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：file 类型变量不带字符串长度限制；代码来源：AI生成
      ...(next.type === 'file' ? {} : { max_length: next.type === 'number' ? 48 : 48000 }),
    })
  } else if (original) {
    // Dify 还有 paragraph / select 等类型；未改动类型时保留原值，避免导出 DSL 时丢失语义。
    const keepType = original.type !== 'string' && original.type !== 'number' && original.type !== 'file' && next.type === 'string'
    variables[index] = { ...original, ...next, type: keepType ? original.type : next.type }
    // 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：切换为 file 类型时移除字符串长度限制；代码来源：AI生成
    if (next.type === 'file') delete variables[index].max_length
  }
  writeStartVariables(variables, variableTargetNodeId.value)
  variableModalOpen.value = false
  variableTargetNodeId.value = null
}

function deleteVariable(index: number) {
  const variables = startVariables.value.map((v) => ({ ...v }))
  variables.splice(index, 1)
  writeStartVariables(variables)
}

function copySelector(selector: string) {
  navigator.clipboard?.writeText(`{{#${selector}#}}`)
}

// 修改人:祝奔；时间：2026-12-11T06:13:52.938Z；修改原因/内容：知识库单选回显与写入，dataset_ids 保持数组以兼容 Dify DSL；代码来源：AI生成
function kbSelectValue(field: NodeField): string {
  const value = getByPath(rawNodeData(), field.path)
  if (Array.isArray(value)) return value.length ? String(value[0]) : ''
  return value == null ? '' : String(value)
}

function onKbSelect(field: NodeField, selected: string | number | null) {
  const data = { ...rawNodeData() }
  const kbId = selected == null || selected === '' ? '' : String(selected)
  const kb = kbOptions.value.find((o) => String(o.id) === kbId)
  setByPath(data, field.path, kbId ? [kbId] : [])
  setByPath(data, 'dataset_name', kb?.name ?? '')
  writeNodeData(data)
}

async function loadKBs() {
  try {
    const res: any = await wikiApi.listKBs()
    kbOptions.value = ((res?.data ?? []) as Array<Record<string, any>>)
      .map((kb) => ({ id: kb.id, name: String(kb.name ?? kb.id ?? '') }))
      .filter((o) => o.id !== undefined && o.id !== null && o.name)
  } catch {
    kbOptions.value = []
  }
}

async function loadModelOptions() {
  try {
    const res: any = await modelApi.listActiveModels()
    modelOptions.value = ((res.data ?? []) as Array<Record<string, any>>)
      .map((m) => ({
        provider: String(m.providerId ?? ''),
        modelName: String(m.modelName ?? ''),
        label: `${m.providerId ?? ''}/${m.modelName ?? ''}`,
        value: JSON.stringify([m.providerId ?? '', m.modelName ?? '']),
      }))
      .filter((o) => o.provider && o.modelName)
  } catch {
    modelOptions.value = []
  }
}

async function loadExpertOptions() {
  try {
    const res: any = await agentApi.list({ enabled: true })
    expertOptions.value = ((res.data ?? []) as Array<Record<string, any>>)
      .map((a) => ({ id: a.id, name: String(a.name ?? a.id ?? ''), description: a.description ?? undefined }))
      .filter((o) => o.id !== undefined && o.id !== null && o.name)
  } catch {
    expertOptions.value = []
  }
}

// 修改人:祝奔；时间：2026-12-15T04:05:00.000Z；修改原因/内容：加载工作区成员作为审批人候选项，空审批人表示工作区成员均可审批；代码来源：AI生成
async function loadApproverOptions() {
  try {
    const res: any = await workspaceTeamApi.listMembers(workspaceId())
    approverOptions.value = ((res?.data ?? []) as Array<Record<string, any>>)
      .map((m) => ({
        userId: m.userId,
        username: String(m.username ?? ''),
        nickname: String(m.nickname ?? ''),
        role: String(m.role ?? ''),
      }))
      .filter((o) => o.username)
  } catch {
    approverOptions.value = []
  }
}

// 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：实现 MCP 节点连接/工具/入参的加载、回显与写入，入参支持变量绑定与常量；代码来源：AI生成
const mcpServerSelected = computed(() => String(rawNodeData().server_id ?? '').trim() !== '')

const filteredMcpArgOptions = computed<SelectorOption[]>(() => {
  const q = mcpArgSearch.value.trim().toLowerCase()
  return q ? selectorOptions.value.filter((opt) => opt.label.toLowerCase().includes(q)) : selectorOptions.value
})

async function loadMcpServers() {
  try {
    const res: any = await mcpApi.list()
    mcpServerOptions.value = ((res?.data ?? []) as Array<Record<string, any>>)
      .filter((s) => s?.enabled === true)
      .map((s) => ({ id: s.id, name: String(s.name ?? s.id ?? '') }))
      .filter((o) => o.id !== undefined && o.id !== null && o.name)
  } catch {
    mcpServerOptions.value = []
  }
}

async function loadMcpTools(serverId: string | number) {
  if (!serverId) {
    mcpToolOptions.value = []
    return
  }
  try {
    const res: any = await mcpApi.listTools(serverId)
    mcpToolOptions.value = ((res?.data ?? []) as McpToolDescriptor[])
      .filter((tool) => tool && String(tool.name ?? '').trim())
  } catch {
    mcpToolOptions.value = []
  }
}

function normalizeMcpType(prop: Record<string, any>): string {
  const raw = String(prop?.type ?? 'string').toLowerCase()
  if (raw === 'integer') return 'number'
  if (raw === 'array') {
    const itemType = String(prop?.items?.type ?? 'string').toLowerCase()
    if (itemType === 'number' || itemType === 'integer') return 'array[number]'
    if (itemType === 'object') return 'array[object]'
    return 'array[string]'
  }
  return raw
}

function schemaToArgRows(schema: unknown): McpArgRow[] {
  let parsed: any = schema
  if (typeof parsed === 'string') {
    try { parsed = JSON.parse(parsed) } catch { parsed = {} }
  }
  const properties = parsed && typeof parsed === 'object' && parsed.properties && typeof parsed.properties === 'object'
    ? parsed.properties as Record<string, any>
    : {}
  const required = Array.isArray(parsed?.required) ? parsed.required.map((v: any) => String(v)) : []
  return Object.entries(properties).map(([name, raw]) => {
    const prop = raw && typeof raw === 'object' ? raw as Record<string, any> : {}
    return {
      name,
      type: normalizeMcpType(prop),
      required: required.includes(name),
      description: String(prop.description ?? ''),
      value_type: 'constant' as const,
      value: '',
      value_selector: [],
      enum: Array.isArray(prop.enum) ? prop.enum : undefined,
    }
  })
}

function mcpArgValueText(value: any): string {
  if (value === null || value === undefined) return ''
  if (typeof value === 'object') {
    try { return JSON.stringify(value) } catch { return String(value) }
  }
  return String(value)
}

function parseMcpArgValue(type: string, text: string): any {
  if (type === 'number') {
    const n = Number(text)
    return text.trim() !== '' && !Number.isNaN(n) ? n : text
  }
  if (type === 'boolean') return text === 'true'
  if (type === 'object' || type.startsWith('array[')) {
    try { return JSON.parse(text) } catch { return text }
  }
  return text
}

function saveMcpArgRows() {
  const data = { ...rawNodeData() }
  const parameters: Record<string, any> = {}
  mcpArgRows.value.forEach((row) => {
    parameters[row.name] = {
      type: row.type,
      required: row.required,
      description: row.description,
      value_type: row.value_type,
      value: row.value_type === 'constant' ? row.value : '',
      value_selector: row.value_type === 'variable' ? [...row.value_selector] : [],
    }
  })
  setByPath(data, 'tool_parameters', parameters)
  writeNodeData(data)
}

function onMcpServerSelect(field: NodeField, selected: string | number | null) {
  const id = selected == null || selected === '' ? '' : String(selected)
  const server = mcpServerOptions.value.find((o) => String(o.id) === id)
  const data = { ...rawNodeData() }
  setByPath(data, field.path, id)
  setByPath(data, 'server_name', server?.name ?? '')
  setByPath(data, 'tool_name', '')
  setByPath(data, 'tool_schema_snapshot', null)
  setByPath(data, 'tool_parameters', {})
  writeNodeData(data)
  mcpArgRows.value = []
  mcpArgMenuIndex.value = null
  if (id) void loadMcpTools(id)
}

function onMcpToolSelect(field: NodeField, selected: string | number | null) {
  const name = selected == null ? '' : String(selected)
  const tool = mcpToolOptions.value.find((o) => o.name === name)
  const rows = tool ? schemaToArgRows(tool.inputSchema) : []
  const data = { ...rawNodeData() }
  setByPath(data, field.path, name)
  setByPath(data, 'tool_schema_snapshot', tool
    ? { name: tool.name, description: tool.description ?? '', inputSchema: tool.inputSchema ?? {} }
    : null)
  writeNodeData(data)
  mcpArgRows.value = rows
  mcpArgMenuIndex.value = null
  saveMcpArgRows()
}

function setMcpArgMode(index: number, mode: 'constant' | 'variable') {
  const row = mcpArgRows.value[index]
  if (!row) return
  row.value_type = mode
  if (mode === 'variable' && !row.value_selector.length) {
    const first = selectorOptions.value[0]
    if (first) row.value_selector = [...first.value]
  }
  saveMcpArgRows()
}

function onMcpArgConstant(index: number, event: Event) {
  const row = mcpArgRows.value[index]
  if (!row) return
  const text = (event.target as HTMLInputElement | HTMLSelectElement).value
  row.value = parseMcpArgValue(row.type, text)
  saveMcpArgRows()
}

function openMcpArgMenu(index: number) {
  mcpArgMenuIndex.value = index
  mcpArgSearch.value = ''
}

function onMcpArgSearch(event: Event) {
  mcpArgSearch.value = (event.target as HTMLInputElement).value
}

function chooseMcpArgVariable(index: number, option: SelectorOption) {
  const row = mcpArgRows.value[index]
  if (!row) return
  row.value_selector = [...option.value]
  row.value_type = 'variable'
  saveMcpArgRows()
  mcpArgMenuIndex.value = null
  mcpArgSearch.value = ''
}

function restoreMcpArgs() {
  const data = rawNodeData() as Record<string, any>
  mcpArgMenuIndex.value = null
  mcpArgSearch.value = ''
  if (data?.type !== 'mcp') {
    mcpArgRows.value = []
    mcpToolOptions.value = []
    return
  }
  const parameters = data.tool_parameters
  mcpArgRows.value = parameters && typeof parameters === 'object' && !Array.isArray(parameters)
    ? Object.entries(parameters).map(([name, raw]: [string, any]) => ({
        name,
        type: String(raw?.type ?? 'string'),
        required: Boolean(raw?.required),
        description: String(raw?.description ?? ''),
        value_type: raw?.value_type === 'variable' ? 'variable' as const : 'constant' as const,
        value: raw?.value ?? '',
        value_selector: Array.isArray(raw?.value_selector) ? [...raw.value_selector] : [],
        enum: Array.isArray(raw?.enum) ? raw.enum : undefined,
      }))
    : []
  const serverId = String(data.server_id ?? '')
  if (serverId) void loadMcpTools(serverId)
  else mcpToolOptions.value = []
}

onMounted(async () => {
  await reload()
  // 修改人:祝奔；时间：2026-12-15T04:05:00.000Z；修改原因/内容：并行加载工作区成员供审批人单选；代码来源：AI生成
  await Promise.all([loadModelOptions(), loadExpertOptions(), loadKBs(), loadMcpServers(), loadApproverOptions()])
})
</script>

<style scoped>
.dify-page { display: flex; flex-direction: column; gap: 14px; }
.dify-header { justify-content: space-between; align-items: center; gap: 12px; }
.header-actions { display: flex; gap: 8px; flex-wrap: wrap; }
.library-search { flex: 1; display: flex; align-items: center; gap: 8px; padding: 7px 12px; background: var(--mc-bg-muted); border: 1px solid var(--mc-border-light); border-radius: 10px; color: var(--mc-text-tertiary); transition: border-color .15s; max-width: 360px; }
.library-search:focus-within { border-color: var(--mc-primary); }
.library-search-input { flex: 1; border: none; background: transparent; font-size: 13px; color: var(--mc-text-primary); outline: none; min-width: 0; }
.library-search-input::placeholder { color: var(--mc-text-tertiary); }
.library-search-clear { border: none; background: none; cursor: pointer; color: var(--mc-text-tertiary); font-size: 12px; padding: 0; line-height: 1; }
.library-search-clear:hover { color: var(--mc-text-secondary); }
.card-list { display: flex; flex-direction: column; gap: 12px; }
.list-toolbar { display: flex; align-items: center; gap: 14px; padding: 10px 14px; }
.library-count { display: inline-flex; align-items: center; gap: 6px; font-size: 12px; font-weight: 600; color: var(--mc-text-secondary); }
.workflow-cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 16px; padding-bottom: 4px; }
.workflow-card {
  position: relative; display: flex; flex-direction: column; gap: 10px; padding: 18px;
  text-align: left; cursor: pointer; font-family: inherit;
  transition: transform .15s ease, box-shadow .15s ease, border-color .15s ease;
}
.workflow-card:hover { transform: translateY(-2px); box-shadow: 0 8px 24px rgba(0,0,0,.10); border-color: var(--mc-border); }
.workflow-card:focus-visible { outline: 2px solid var(--mc-primary); outline-offset: 2px; }
.card-top { display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; }
/* 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：卡片发布状态徽标样式；代码来源：AI生成 */
.card-top-meta { display: flex; flex-direction: column; align-items: flex-end; gap: 6px; }
.card-status { font-size: 10px; padding: 3px 7px; border-radius: 999px; background: var(--mc-primary-bg); color: var(--mc-primary); white-space: nowrap; }
.card-status--dirty { background: rgba(230,126,34,.12); color: #e67e22; }
.card-status--draft { background: var(--mc-bg-muted); color: var(--mc-text-tertiary); }
/* 修改人:祝奔；时间：2026-12-16T02:12:15.564Z；修改原因/内容：卡片待审批气泡徽标样式，脉冲动画突出提醒；代码来源：AI生成 */
.card-approval-badge { display: inline-flex; align-items: center; gap: 3px; padding: 3px 7px; border-radius: 999px; background: #e74c3c; color: #fff; font-size: 10px; font-weight: 700; cursor: pointer; box-shadow: 0 2px 6px rgba(231,76,60,.3); animation: approval-badge-pulse 2s ease-in-out infinite; }
.card-approval-badge:hover { background: #c0392b; }
@keyframes approval-badge-pulse { 0%, 100% { transform: scale(1); } 50% { transform: scale(1.07); } }
.card-icon { width: 44px; height: 44px; border-radius: 12px; display: flex; align-items: center; justify-content: center; font-size: 20px; font-weight: 700; letter-spacing: -.02em; flex-shrink: 0; }
.card-mode { flex: none; font-size: 11px; padding: 4px 8px; border-radius: 999px; background: var(--mc-bg-muted); color: var(--mc-text-secondary); }
.card-body { display: flex; flex-direction: column; gap: 4px; min-height: 56px; }
.card-name { margin: 0; font-size: 15px; font-weight: 700; color: var(--mc-text-primary); letter-spacing: -.01em; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.card-desc { margin: 0; font-size: 12.5px; color: var(--mc-text-secondary); line-height: 1.5; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.card-desc--muted { color: var(--mc-text-tertiary); font-style: italic; }
.card-footer { display: flex; align-items: flex-end; justify-content: space-between; gap: 8px; margin-top: auto; padding-top: 12px; border-top: 1px solid var(--mc-border-light); }
.card-meta { display: flex; flex-direction: column; gap: 2px; font-size: 11px; color: var(--mc-text-tertiary); font-variant-numeric: tabular-nums; min-width: 0; }
.card-menu-anchor { position: relative; flex: none; opacity: 0; transform: translateY(2px); transition: opacity .15s ease, transform .15s ease; }
.workflow-card:hover .card-menu-anchor, .workflow-card:focus-within .card-menu-anchor, .card-menu-anchor.menu-open { opacity: 1; transform: translateY(0); }
.card-menu-trigger { width: 28px; height: 28px; display: inline-flex; align-items: center; justify-content: center; border: 1px solid var(--mc-border-light); border-radius: 8px; background: var(--mc-bg-elevated); color: var(--mc-text-tertiary); cursor: pointer; font-size: 16px; padding: 0; }
.card-menu-trigger:hover { color: var(--mc-primary); border-color: var(--mc-primary); background: var(--mc-primary-bg); }
.card-menu { position: absolute; right: 0; bottom: 34px; min-width: 120px; padding: 4px; z-index: 20; border: 1px solid var(--mc-border-light); border-radius: 10px; background: var(--mc-bg-elevated); box-shadow: 0 8px 24px rgba(0,0,0,.14); }
.card-menu button { display: block; width: 100%; text-align: left; padding: 6px 8px; border: 0; background: transparent; cursor: pointer; font-size: 12px; border-radius: 6px; color: var(--mc-text-primary); }
.card-menu button:hover { background: var(--mc-bg-muted); color: var(--mc-primary); }
.card-menu button.danger { color: var(--mc-danger); }
.card-menu button.danger:hover { background: rgba(245,108,108,.08); }
.cards-empty { grid-column: 1 / -1; padding: 48px 16px; text-align: center; color: var(--mc-text-tertiary); font-size: 14px; }
.card-pager { display: flex; justify-content: center; margin-top: 18px; }
.dify-grid { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 12px; min-height: 640px; }
.dify-inspector, .dify-editor { border: 1px solid var(--mc-border, #ddd); border-radius: 8px; background: var(--mc-panel, #fff); }
.inspector-title { padding: 10px 12px; font-weight: 600; border-bottom: 1px solid var(--mc-border, #eee); }
.inspector-title.sub { border-top: 1px solid var(--mc-border, #eee); margin-top: 8px; }
.inspector-title.with-action { display: flex; align-items: center; justify-content: space-between; }
.link-btn { border: 0; background: transparent; color: var(--mc-primary); cursor: pointer; font-size: 11px; padding: 0; }
.link-btn:hover { text-decoration: underline; }
.var-empty { padding: 10px 12px; }
.start-var-row { padding: 8px 12px; border-bottom: 1px solid var(--mc-border-light); cursor: pointer; }
.start-var-row:hover { background: var(--mc-bg-muted); }
.start-var-line { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.start-var-label { font-size: 12px; font-weight: 600; color: var(--mc-text-primary); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.start-var-type { flex: none; font-size: 10px; color: var(--mc-text-tertiary); }
.start-var-meta { display: flex; align-items: center; gap: 8px; margin-top: 4px; font-size: 10px; color: var(--mc-text-tertiary); }
.start-var-meta code { font-family: monospace; }
.row-delete { margin-left: auto; border: 0; background: transparent; color: var(--mc-text-tertiary); cursor: pointer; font-size: 10px; padding: 0; }
.row-delete:hover { color: var(--mc-danger); }
.check-field { display: flex; align-items: center; gap: 8px; padding: 6px 12px; font-size: 12px; color: var(--mc-text-secondary); }
.check-field input { accent-color: var(--mc-primary); }
.desc-input { width: calc(100% - 24px); margin: 6px 12px; padding: 6px; border: 1px solid var(--mc-border); border-radius: 8px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); font-family: inherit; font-size: 12px; resize: vertical; }
.var-editor { padding: 0 12px 6px; }
.var-editor-row { display: grid; grid-template-columns: 1fr 104px; gap: 4px; align-items: center; margin-bottom: 6px; }
.var-editor-row input, .var-editor-row select { min-width: 0; padding: 6px; border: 1px solid var(--mc-border); border-radius: 6px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); font-family: inherit; font-size: 12px; }
.var-editor-row input:nth-of-type(2) { grid-column: 1 / -1; }
.selector-combo { position: relative; grid-column: 1 / -1; }
.selector-combo input { width: 100%; }
.selector-menu {
  position: absolute; left: 0; right: 0; top: 100%; z-index: 30; max-height: 220px; overflow: auto;
  padding: 4px; border: 1px solid var(--mc-border-light); border-radius: 8px;
  background: var(--mc-bg-elevated); box-shadow: 0 8px 24px rgba(0,0,0,.16);
}
.selector-menu button { display: block; width: 100%; text-align: left; padding: 6px 8px; border: 0; border-radius: 6px; background: transparent; color: var(--mc-text-primary); font-size: 12px; cursor: pointer; }
.selector-menu button:hover { background: var(--mc-bg-muted); color: var(--mc-primary); }
.var-editor-row .row-delete { grid-column: 1 / -1; justify-self: end; }
.prompt-fields { padding: 0 12px 6px; }
.prompt-item { margin-bottom: 8px; padding: 8px; border: 1px solid var(--mc-border-light); border-radius: 8px; }
.prompt-item-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 6px; }
.prompt-insert { position: relative; }
.prompt-insert .selector-menu { left: auto; right: 0; width: 240px; }
.condition-editor { padding: 0 12px 6px; }
.condition-case { margin-bottom: 10px; padding: 8px; border: 1px solid var(--mc-border-light); border-radius: 8px; }
/* 修改人:祝奔；时间：2026-12-14T07:52:13.714Z；修改原因/内容：分支 AND/OR 组合选择器样式；代码来源：AI生成 */
.condition-case-title { display: flex; align-items: center; justify-content: space-between; gap: 6px; font-size: 11px; font-weight: 600; color: var(--mc-text-secondary); margin-bottom: 6px; }
.condition-logic-select { flex: none; padding: 2px 4px; border: 1px solid var(--mc-border); border-radius: 6px; background: var(--mc-bg-elevated); color: var(--mc-text-secondary); font-family: inherit; font-size: 10px; font-weight: 400; cursor: pointer; }
.condition-row { display: grid; grid-template-columns: 1fr 110px 1fr 20px; gap: 4px; align-items: start; margin-bottom: 6px; }
.condition-row input, .condition-row select { min-width: 0; padding: 6px; border: 1px solid var(--mc-border); border-radius: 6px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); font-family: inherit; font-size: 11px; }
.condition-row .row-delete { grid-column: 4; align-self: center; }
.condition-row .selector-combo { min-width: 0; }
.condition-row .link-btn { grid-column: 3; }
.condition-value { min-width: 0; }
.condition-value > input, .condition-value > select { width: 100%; padding: 6px; border: 1px solid var(--mc-border); border-radius: 6px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); font-family: inherit; font-size: 11px; }
.value-mode { display: flex; gap: 8px; margin-bottom: 4px; font-size: 10px; color: var(--mc-text-secondary); }
.value-mode label { display: inline-flex; align-items: center; gap: 3px; cursor: pointer; }
.value-mode input { accent-color: var(--mc-primary); }
.prompt-item select, .prompt-item textarea { width: 100%; padding: 6px; border: 1px solid var(--mc-border); border-radius: 6px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); font-family: inherit; font-size: 12px; }
.template-editor { padding: 0 12px 6px; }
.template-editor textarea { width: 100%; padding: 6px; border: 1px solid var(--mc-border); border-radius: 6px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); font-family: inherit; font-size: 12px; }
.selector-field { padding: 0 12px 6px; }
.selector-value { width: 100%; margin-top: 6px; padding: 6px; border: 1px solid var(--mc-border); border-radius: 6px; background: var(--mc-bg-muted); color: var(--mc-text-secondary); font-family: monospace; font-size: 11px; }
/* 修改人:祝奔；时间：2026-12-11T09:27:24.892Z；修改原因/内容：MCP 节点入参编辑区样式；代码来源：AI生成 */
.mcp-args-editor { padding: 0 12px 6px; }
.mcp-hint { font-size: 11px; color: var(--mc-text-tertiary); padding: 2px 0; }
.mcp-arg-row { margin-bottom: 8px; padding: 8px; border: 1px solid var(--mc-border-light); border-radius: 8px; }
.mcp-arg-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.mcp-arg-name { font-size: 12px; font-weight: 600; color: var(--mc-text-primary); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.mcp-arg-name em { color: var(--mc-danger); font-style: normal; }
.mcp-arg-type { flex: none; font-size: 10px; color: var(--mc-text-tertiary); }
.mcp-arg-desc { margin-top: 3px; font-size: 10px; color: var(--mc-text-tertiary); line-height: 1.4; max-height: 28px; overflow: hidden; }
.mcp-arg-modes { display: flex; gap: 10px; margin: 6px 0 4px; font-size: 10px; color: var(--mc-text-secondary); }
.mcp-arg-modes label { display: inline-flex; align-items: center; gap: 3px; cursor: pointer; }
.mcp-arg-modes input { accent-color: var(--mc-primary); }
.mcp-arg-value { width: 100%; padding: 6px; border: 1px solid var(--mc-border); border-radius: 6px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); font-family: inherit; font-size: 12px; }
.prompt-item select { width: 110px; }
.dify-editor { display: flex; flex-direction: column; min-width: 0; }
.editor-title-bar { text-align: center; padding: 10px 12px 8px; border-bottom: 1px solid var(--mc-border-light, var(--mc-border, #eee)); }
.editor-title-name { font-size: 18px; font-weight: 700; color: var(--mc-text-primary); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.editor-title-desc { margin-top: 2px; font-size: 12px; color: var(--mc-text-tertiary); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
/* 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：编辑器发布状态徽标样式；代码来源：AI生成 */
.editor-status-row { display: flex; justify-content: center; margin-top: 6px; }
.publish-badge { display: inline-flex; align-items: center; padding: 2px 8px; border-radius: 999px; font-size: 11px; font-weight: 600; background: var(--mc-primary-bg); color: var(--mc-primary); }
.publish-badge--dirty { background: rgba(230,126,34,.12); color: #e67e22; }
.publish-badge--draft { background: var(--mc-bg-muted); color: var(--mc-text-tertiary); }
.editor-header { display: flex; gap: 8px; align-items: center; padding: 8px; border-bottom: 1px solid var(--mc-border, #eee); }
.editor-actions { display: flex; gap: 6px; flex-wrap: wrap; justify-content: center; width: 100%; }
.editor-stats { display: flex; gap: 16px; padding: 6px 10px; font-size: 12px; color: var(--mc-text-muted, #888); }
.dify-canvas-wrap { flex: 1; min-height: 420px; position: relative; }
.dify-canvas { width: 100%; height: 100%; }
.canvas-empty { display: grid; place-items: center; height: 100%; color: var(--mc-text-muted, #888); }
.canvas-context-menu {
  position: fixed; z-index: 2500; min-width: 160px; max-height: 320px; overflow: auto; padding: 4px;
  border: 1px solid var(--mc-border-light); border-radius: 10px; background: var(--mc-bg-elevated);
  box-shadow: 0 8px 24px rgba(0,0,0,.16);
}
.context-menu-title { padding: 6px 8px 4px; font-size: 11px; font-weight: 600; color: var(--mc-text-tertiary); }
.canvas-context-menu button { display: block; width: 100%; text-align: left; padding: 6px 8px; border: 0; border-radius: 6px; background: transparent; color: var(--mc-text-primary); font-size: 12px; cursor: pointer; }
.canvas-context-menu button:hover { background: var(--mc-bg-muted); color: var(--mc-primary); }
.canvas-context-menu button.danger { color: var(--mc-danger); }
.canvas-context-menu button.danger:hover { background: rgba(245,108,108,.08); }
.diagnostics { border-top: 1px solid var(--mc-border, #eee); max-height: 150px; overflow: auto; padding: 6px 10px; }
.diag-title { font-weight: 600; margin-bottom: 4px; }
.diag-row { display: flex; gap: 8px; font-size: 12px; padding: 2px 0; }
.diag-row.error { color: #c62828; }
.diag-row.warning { color: #ef6c00; }
.diag-code, .diag-node { font-family: monospace; }
.diag-empty { font-size: 12px; color: var(--mc-text-muted, #888); }
.field { display: flex; flex-direction: column; gap: 4px; padding: 6px 12px; font-size: 12px; }
.field input, .field textarea, .field select { padding: 6px; border: 1px solid var(--mc-border, #ccc); border-radius: 4px; font-family: inherit; }
.var-groups { padding: 6px 12px; max-height: 220px; overflow: auto; }
.var-group-title { font-size: 11px; font-weight: 600; margin: 6px 0 2px; }
.var-option { display: block; width: 100%; text-align: left; border: 0; background: transparent; padding: 2px 0; cursor: pointer; font-family: monospace; font-size: 11px; }
.full { width: calc(100% - 24px); margin: 0 12px; }
.btn-ghost, .btn-primary, .btn-danger { display: inline-flex; align-items: center; gap: 6px; padding: 8px 14px; border-radius: 11px; font-size: 13px; font-weight: 600; cursor: pointer; transition: opacity .15s, background .15s, border-color .15s; }
.btn-primary { background: linear-gradient(135deg, var(--mc-primary), var(--mc-primary-hover)); border: 1px solid transparent; color: #fff; box-shadow: var(--mc-shadow-soft); }
.btn-primary:hover { opacity: .9; }
.btn-ghost { background: var(--mc-bg-elevated); color: var(--mc-text-primary); border: 1px solid var(--mc-border); }
.btn-ghost:hover { background: var(--mc-bg-muted); }
.btn-danger { background: rgba(192,57,43,.08); color: #c0392b; border: 1px solid rgba(192,57,43,.3); }
.btn-danger:hover { background: rgba(192,57,43,.14); }
button:disabled { opacity: .5; cursor: not-allowed; }
.visually-hidden { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0,0,0,0); }
.modal-backdrop { position: fixed; inset: 0; background: rgba(0,0,0,.45); display: grid; place-items: center; z-index: 2000; }
.modal { width: min(560px, 90vw); background: var(--mc-panel, #fff); border-radius: 10px; padding: 16px; }
.modal-title { font-size: 16px; font-weight: 700; margin-bottom: 10px; }
.import-file-hint { font-size: 12px; color: var(--mc-text-muted, #888); padding: 0 12px 6px; }
.file-picker { display: inline-flex; padding: 0 12px; cursor: pointer; }
.file-picker input { display: none; }
.file-name { padding: 8px 12px; font-size: 12px; font-family: monospace; }
.modal-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 10px; }
/* 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：发布确认弹框说明文案样式；代码来源：AI生成 */
.publish-hint { font-size: 12px; color: var(--mc-text-secondary); line-height: 1.5; padding-bottom: 8px; }
.child-node-list { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; }
.child-node-option { display: flex; align-items: center; gap: 8px; padding: 10px; border: 1px solid var(--mc-border-light); border-radius: 10px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); cursor: pointer; font-size: 12px; text-align: left; }
.child-node-option:hover { border-color: var(--mc-primary); background: var(--mc-primary-bg); }
.child-node-icon { flex: none; width: 24px; height: 24px; border-radius: 7px; display: grid; place-items: center; background: var(--mc-primary-bg); color: var(--mc-primary); font-size: 10px; font-weight: 700; }
.debug-backdrop { position: fixed; inset: 0; z-index: 2200; background: rgba(0,0,0,.28); display: flex; justify-content: flex-end; }
/* 修改人:祝奔；时间：2026-12-14T09:32:41.000Z；修改原因/内容：版本历史抽屉悬浮在左侧，右侧属性面板保持可见可操作；代码来源：AI生成 */
.debug-backdrop--floating { justify-content: flex-start; align-items: stretch; padding: 16px; background: transparent; pointer-events: none; }
.debug-backdrop--floating .debug-drawer { width: min(420px, 42vw); pointer-events: auto; border: 1px solid var(--mc-border); border-radius: 12px; box-shadow: 0 12px 40px rgba(0,0,0,.18); }
/* 修改人:祝奔；时间：2026-12-24T07:00:06.403Z；修改原因/内容：保存调试与运行记录抽屉右侧悬浮，透明背景不拦截画布，保留圆角边框与阴影；代码来源：AI生成 */
.debug-backdrop--side { justify-content: flex-end; align-items: stretch; padding: 16px; background: transparent; pointer-events: none; }
.debug-backdrop--side .debug-drawer { width: min(520px, 42vw); pointer-events: auto; border: 1px solid var(--mc-border); border-radius: 12px; box-shadow: 0 12px 40px rgba(0,0,0,.18); }
.inspector-fieldset { border: 0; margin: 0; padding: 0; min-width: 0; }
.dify-inspector--readonly { opacity: .92; }
/* 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：调试与运行记录抽屉加宽，便于查看运行详情；代码来源：AI生成 */
.debug-drawer { width: min(720px, 94vw); height: 100%; display: flex; flex-direction: column; background: var(--mc-bg-elevated); box-shadow: -8px 0 32px rgba(0,0,0,.18); }
.debug-header { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; padding: 16px; border-bottom: 1px solid var(--mc-border-light); }
.debug-title { font-size: 16px; font-weight: 700; color: var(--mc-text-primary); }
.debug-hint { margin-top: 4px; font-size: 11px; color: var(--mc-text-tertiary); line-height: 1.5; }
.debug-chat { flex: 1; overflow: auto; padding: 16px; display: flex; flex-direction: column; gap: 12px; }
.debug-message { max-width: 92%; padding: 10px 12px; border-radius: 12px; background: var(--mc-bg-muted); }
.debug-message.user { align-self: flex-end; background: var(--mc-primary-bg); }
.debug-message.assistant { align-self: flex-start; }
.debug-role { font-size: 10px; font-weight: 600; color: var(--mc-text-tertiary); margin-bottom: 4px; }
.debug-message pre { margin: 0; white-space: pre-wrap; word-break: break-word; font-family: monospace; font-size: 12px; color: var(--mc-text-primary); }
.debug-form { border-top: 1px solid var(--mc-border-light); padding: 10px 0 12px; max-height: 46%; overflow: auto; }
.debug-actions { display: flex; justify-content: flex-end; gap: 8px; padding: 10px 12px 0; }
/* 修改人:祝奔；时间：2026-12-14T05:57:13.618Z；修改原因/内容：调试详情抽屉与耗时/详情按钮样式；代码来源：AI生成 */
.debug-header-main { display: flex; align-items: flex-start; gap: 8px; }
.debug-back-btn { flex: none; width: 26px; height: 26px; border: 1px solid var(--mc-border-light); border-radius: 8px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); cursor: pointer; font-size: 14px; line-height: 1; }
.debug-back-btn:hover { color: var(--mc-primary); border-color: var(--mc-primary); }
.debug-message-meta { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-top: 8px; padding-top: 6px; border-top: 1px solid var(--mc-border-light); font-size: 11px; color: var(--mc-text-tertiary); }
.debug-detail-btn { display: inline-flex; align-items: center; justify-content: center; width: 24px; height: 24px; padding: 0; border: 1px solid var(--mc-border-light); border-radius: 6px; background: var(--mc-bg-elevated); color: var(--mc-text-secondary); cursor: pointer; }
.debug-detail-btn:hover { color: var(--mc-primary); border-color: var(--mc-primary); }
.debug-detail { flex: 1; overflow: auto; padding: 12px; }
.detail-summary { display: flex; flex-direction: column; gap: 6px; padding: 10px 12px; margin-bottom: 12px; border: 1px solid var(--mc-border-light); border-radius: 10px; background: var(--mc-bg-muted); font-size: 12px; }
.detail-summary > div { display: flex; justify-content: space-between; gap: 10px; }
.detail-summary span { color: var(--mc-text-tertiary); }
.detail-summary b.ok { color: #22c55e; }
.detail-summary b.error { color: #ef4444; }
/* 修改人:祝奔；时间：2026-12-15T04:30:00.000Z；修改原因/内容：运行详情待审批/运行中状态色；代码来源：AI生成 */
.detail-summary b.pending { color: #b7950b; }
.detail-summary b.running { color: #3b82f6; }
.detail-node { margin-bottom: 8px; border: 1px solid var(--mc-border-light); border-radius: 8px; overflow: hidden; }
.detail-node--error { border-color: rgba(239,68,68,.5); }
.detail-node-head { display: flex; align-items: center; gap: 6px; width: 100%; padding: 8px 10px; border: 0; background: var(--mc-bg-elevated); color: var(--mc-text-primary); cursor: pointer; font-size: 12px; text-align: left; }
.detail-node-head:hover { background: var(--mc-bg-muted); }
.detail-status { flex: none; width: 18px; height: 18px; display: grid; place-items: center; border-radius: 50%; color: #fff; font-size: 10px; font-weight: 800; }
.detail-status.ok { background: #22c55e; }
.detail-status.error { background: #ef4444; }
.detail-status.warning { background: #f59e0b; }
.detail-status.muted { background: #999; }
.detail-status.running { background: #3b82f6; }
.detail-node-name { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-weight: 600; }
.detail-node-type { flex: none; font-size: 10px; color: var(--mc-text-tertiary); }
.detail-node-time { flex: none; font-size: 10px; color: var(--mc-text-secondary); font-variant-numeric: tabular-nums; }
.detail-chevron { flex: none; color: var(--mc-text-tertiary); }
.detail-node-body { padding: 4px 10px 10px; border-top: 1px solid var(--mc-border-light); }
.detail-section { margin-top: 8px; }
.detail-label { display: block; margin-bottom: 4px; font-size: 11px; font-weight: 600; color: var(--mc-text-secondary); }
.detail-section pre { margin: 0; padding: 8px; max-height: 180px; overflow: auto; border-radius: 6px; background: var(--mc-bg-muted); color: var(--mc-text-primary); font-family: monospace; font-size: 11px; white-space: pre-wrap; word-break: break-word; }
.detail-section--error .detail-label { color: #ef4444; }
.detail-section--error pre { background: rgba(239,68,68,.08); color: #c0392b; }
/* 修改人:祝奔；时间：2026-12-14T06:52:32.330Z；修改原因/内容：运行详情迭代分组与轮次层级样式；代码来源：AI生成 */
.detail-node--iteration { margin-top: 10px; border-color: var(--mc-primary); }
.detail-node--child { background: var(--mc-bg-elevated); }
.detail-round { margin-bottom: 6px; border: 1px solid var(--mc-border-light); border-radius: 8px; overflow: hidden; }
.detail-round--error { border-color: rgba(239,68,68,.5); }
.detail-round-head { display: flex; align-items: center; gap: 6px; width: 100%; padding: 7px 10px; border: 0; background: var(--mc-bg-muted); color: var(--mc-text-primary); cursor: pointer; font-size: 12px; text-align: left; }
.detail-round-head:hover { background: var(--mc-primary-bg); }
.detail-round-name { flex: none; font-weight: 600; }
.detail-round-count { margin-left: auto; flex: none; font-size: 10px; color: var(--mc-text-tertiary); }
.detail-round-empty { padding: 8px 10px; }
/* 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：运行记录列表与状态徽标样式；代码来源：AI生成 */
/* 修改人:祝奔；时间：2026-12-14T08:48:28.000Z；修改原因/内容：运行记录工具栏增加日期范围区域并允许换行；代码来源：AI生成 */
.history-toolbar { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px; padding: 10px 12px; border-bottom: 1px solid var(--mc-border-light); }
.history-filters { display: flex; gap: 6px; }
.history-range { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.history-range .el-date-editor { max-width: 280px; }
.history-filter { padding: 4px 10px; border: 1px solid var(--mc-border-light); border-radius: 999px; background: var(--mc-bg-elevated); color: var(--mc-text-secondary); font-size: 11px; cursor: pointer; }
.history-filter.active, .history-filter:hover { border-color: var(--mc-primary); color: var(--mc-primary); background: var(--mc-primary-bg); }
.history-list { flex: 1; overflow: auto; padding: 8px 12px; }
/* 修改人:祝奔；时间：2026-12-14T09:08:39.000Z；修改原因/内容：运行记录分页条固定在抽屉底部；代码来源：AI生成 */
.history-pager { display: flex; justify-content: center; flex: none; padding: 8px 12px 12px; border-top: 1px solid var(--mc-border-light); }
.history-row { display: flex; flex-direction: column; gap: 6px; width: 100%; padding: 9px 10px; margin-bottom: 8px; border: 1px solid var(--mc-border-light); border-radius: 8px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); cursor: pointer; text-align: left; font-family: inherit; }
.history-row:hover { border-color: var(--mc-primary); background: var(--mc-primary-bg); }
/* 修改人:祝奔；时间：2026-12-14T09:04:19.000Z；修改原因/内容：已查看运行记录行保留高亮，便于返回列表后识别；代码来源：AI生成 */
.history-row--viewed, .history-row--viewed:hover { border-color: var(--mc-primary); background: var(--mc-primary-bg); box-shadow: inset 3px 0 0 var(--mc-primary); }
.history-row-main, .history-row-meta { display: flex; align-items: center; gap: 8px; }
.history-row-meta { justify-content: space-between; }
.history-run-id { flex: none; font-family: monospace; font-size: 11px; color: var(--mc-text-tertiary); }
.history-caller { flex: 1; min-width: 0; font-size: 12px; font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.history-time, .history-elapsed { flex: none; font-size: 11px; color: var(--mc-text-tertiary); font-variant-numeric: tabular-nums; }
.history-status, .history-mode { flex: none; padding: 2px 7px; border-radius: 999px; font-size: 10px; }
.history-status.ok { background: rgba(34,197,94,.12); color: #22c55e; }
.history-status.error { background: rgba(239,68,68,.12); color: #ef4444; }
/* 修改人:祝奔；时间：2026-12-15T04:30:00.000Z；修改原因/内容：待审批/运行中状态徽标样式；代码来源：AI生成 */
.history-status.pending { background: rgba(234,179,8,.14); color: #b7950b; }
.history-status.running { background: rgba(59,130,246,.12); color: #3b82f6; }
.history-mode { background: var(--mc-bg-muted); color: var(--mc-text-secondary); }
.history-mode--debug { background: rgba(59,130,246,.12); color: #3b82f6; }
/* 修改人:祝奔；时间：2026-12-14T09:22:16.000Z；修改原因/内容：版本历史列表、操作菜单与画布查看态提示样式；代码来源：AI生成 */
.version-toolbar { display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 10px 12px; border-bottom: 1px solid var(--mc-border-light); }
.version-hint { font-size: 11px; color: var(--mc-text-tertiary); line-height: 1.5; }
.version-list { flex: 1; overflow: auto; padding: 8px 12px; }
.version-row { position: relative; display: flex; flex-direction: column; gap: 6px; width: 100%; padding: 10px 40px 10px 10px; margin-bottom: 8px; border: 1px solid var(--mc-border-light); border-radius: 8px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); cursor: pointer; text-align: left; font-family: inherit; }
.version-row:hover { border-color: var(--mc-primary); background: var(--mc-primary-bg); }
.version-row--viewing, .version-row--viewing:hover { border-color: var(--mc-primary); background: var(--mc-primary-bg); box-shadow: inset 3px 0 0 var(--mc-primary); }
.version-row-main { display: flex; align-items: center; gap: 8px; }
.version-tag { flex: none; font-size: 13px; font-weight: 700; color: var(--mc-primary); }
.version-current { flex: none; padding: 2px 7px; border-radius: 999px; background: var(--mc-primary-bg); color: var(--mc-primary); font-size: 10px; }
.version-time { margin-left: auto; font-size: 11px; color: var(--mc-text-tertiary); font-variant-numeric: tabular-nums; }
.version-row-sub { display: flex; gap: 8px; font-size: 11px; color: var(--mc-text-tertiary); }
.version-publisher { flex: none; }
.version-note { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.version-more { position: absolute; right: 8px; top: 8px; }
.version-more-btn { width: 24px; height: 24px; padding: 0; border: 1px solid var(--mc-border-light); border-radius: 6px; background: var(--mc-bg-elevated); color: var(--mc-text-tertiary); cursor: pointer; font-size: 14px; line-height: 1; }
.version-more-btn:hover { color: var(--mc-primary); border-color: var(--mc-primary); }
.version-menu { position: absolute; right: 0; top: 28px; z-index: 30; min-width: 110px; padding: 4px; border: 1px solid var(--mc-border-light); border-radius: 8px; background: var(--mc-bg-elevated); box-shadow: 0 8px 24px rgba(0,0,0,.16); }
.version-menu button { display: block; width: 100%; text-align: left; padding: 6px 8px; border: 0; border-radius: 6px; background: transparent; color: var(--mc-text-primary); font-size: 12px; cursor: pointer; }
.version-menu button:hover { background: var(--mc-bg-muted); color: var(--mc-primary); }
.version-pager { display: flex; justify-content: center; flex: none; padding: 8px 12px 12px; border-top: 1px solid var(--mc-border-light); }
.version-view-banner { position: absolute; left: 50%; top: 10px; transform: translateX(-50%); z-index: 20; display: flex; align-items: center; gap: 10px; padding: 6px 12px; border: 1px solid var(--mc-primary); border-radius: 999px; background: var(--mc-bg-elevated); box-shadow: var(--mc-shadow-soft); color: var(--mc-primary); font-size: 12px; white-space: nowrap; }
/* 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：人工审批弹框：工具栏、待办列表、详情与状态徽标样式；代码来源：AI生成 */
.approval-modal { width: min(1000px, 94vw); }
.approval-toolbar { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; padding: 4px 12px 8px; }
/* 修改人:祝奔；时间：2026-12-25T10:30:39.041Z；修改原因/内容：审批流程过滤标签样式；代码来源：AI生成 */
.approval-workflow-filter { display: inline-flex; align-items: center; gap: 6px; padding: 3px 8px; border: 1px solid var(--mc-primary); border-radius: 999px; background: var(--mc-primary-bg); color: var(--mc-primary); font-size: 12px; }
.approval-body { display: grid; grid-template-columns: 340px minmax(0, 1fr); gap: 12px; max-height: 70vh; }
.approval-list { display: flex; flex-direction: column; gap: 6px; min-height: 200px; max-height: 70vh; overflow: auto; padding-right: 4px; }
.approval-row { display: flex; flex-direction: column; gap: 3px; width: 100%; padding: 8px 10px; border: 1px solid var(--mc-border-light); border-radius: 8px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); cursor: pointer; text-align: left; font-family: inherit; }
.approval-row:hover { border-color: var(--mc-primary); background: var(--mc-primary-bg); }
.approval-row--active, .approval-row--active:hover { border-color: var(--mc-primary); box-shadow: inset 3px 0 0 var(--mc-primary); }
.approval-row-title { font-size: 13px; font-weight: 600; }
.approval-row-meta { font-size: 11px; color: var(--mc-text-tertiary); }
.approval-row-status { align-self: flex-start; margin-top: 2px; padding: 1px 6px; border-radius: 999px; font-size: 10px; }
.approval-row-status.ok { background: rgba(34,197,94,.12); color: #22c55e; }
.approval-row-status.error { background: rgba(239,68,68,.12); color: #ef4444; }
.approval-row-status.pending { background: rgba(234,179,8,.14); color: #b7950b; }
.approval-pager { display: flex; justify-content: center; padding: 8px 0; }
.approval-detail { display: flex; flex-direction: column; min-height: 200px; max-height: 70vh; overflow: auto; border: 1px solid var(--mc-border-light); border-radius: 8px; padding: 12px; }
.approval-detail-head { margin-bottom: 8px; }
.approval-detail-title { font-size: 13px; font-weight: 700; color: var(--mc-text-primary); }
.approval-detail-sub { margin-top: 3px; font-size: 11px; color: var(--mc-text-tertiary); }
/* 修改人:祝奔；时间：2026-12-15T06:40:00.000Z；修改原因/内容：待审产物渲染容器与原文切换样式；代码来源：AI生成 */
.approval-material-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 6px; }
.approval-material-label { font-size: 12px; font-weight: 600; color: var(--mc-text-secondary); }
.approval-material { flex: 1; min-height: 120px; max-height: 44vh; overflow: auto; border-radius: 6px; background: var(--mc-bg-muted); color: var(--mc-text-primary); }
.approval-material--raw { margin: 0; padding: 10px; font-family: monospace; font-size: 12px; white-space: pre-wrap; word-break: break-word; }
.approval-material--rendered { padding: 10px 12px; font-size: 13px; line-height: 1.6; }
.approval-material--rendered :deep(pre) { max-height: 32vh; }
.approval-hint { margin-top: 6px; font-size: 11px; color: var(--mc-text-secondary); }
/* 修改人:祝奔；时间：2026-12-16T01:54:17.475Z；修改原因/内容：审批续跑进度区样式：节点状态、耗时与专家流式输出；代码来源：AI生成 */
.approval-resume { margin-top: 10px; padding: 8px 10px; border: 1px solid var(--mc-border-light); border-radius: 8px; background: var(--mc-bg-muted); }
.approval-resume-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 6px; font-size: 12px; font-weight: 600; color: var(--mc-text-secondary); }
.approval-resume-flag { font-size: 10px; font-weight: 500; color: #22c55e; }
.approval-resume-row { display: flex; align-items: center; gap: 6px; padding: 4px 0; border-top: 1px solid var(--mc-border-light); font-size: 11px; color: var(--mc-text-primary); }
.approval-resume-dot { flex: none; width: 18px; height: 18px; display: grid; place-items: center; border-radius: 50%; color: #fff; font-size: 10px; font-weight: 800; }
.approval-resume-name { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-weight: 600; }
.approval-resume-type { flex: none; font-size: 10px; color: var(--mc-text-tertiary); }
.approval-resume-time { flex: none; font-size: 10px; color: var(--mc-text-secondary); font-variant-numeric: tabular-nums; }
.approval-resume-text { margin: 8px 0 0; padding: 8px; max-height: 20vh; overflow: auto; border-radius: 6px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); font-family: monospace; font-size: 11px; white-space: pre-wrap; word-break: break-word; }
.toast { position: fixed; bottom: 24px; left: 50%; transform: translateX(-50%); background: #222; color: #fff; padding: 8px 16px; border-radius: 6px; z-index: 3000; }
/* 修改人:祝奔；时间：2026-12-24T07:21:04.280Z；修改原因/内容：调试抽屉 file 类型变量上传入口与绝对路径展示样式；代码来源：AI生成 */
.debug-file-field { gap: 6px; }
.debug-file-picker { display: flex; align-items: center; gap: 10px; }
.debug-file-btn { position: relative; overflow: hidden; padding: 6px 10px; font-size: 12px; }
.debug-file-btn input { position: absolute; inset: 0; width: 100%; height: 100%; padding: 0; border: 0; opacity: 0; cursor: pointer; }
.debug-file-btn input:disabled { cursor: not-allowed; }
.debug-file-meta { display: flex; flex-direction: column; gap: 2px; font-size: 11px; color: var(--mc-text-tertiary); }
.debug-file-name { font-weight: 600; color: var(--mc-text-secondary); }
.debug-file-path { font-family: monospace; word-break: break-all; color: var(--mc-primary); }
/* 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：元数据编辑弹框图标选择入口样式；代码来源：AI生成 */
.meta-icon-trigger { display: flex; align-items: center; gap: 10px; width: 100%; padding: 8px 10px; border: 1px solid var(--mc-border); border-radius: 8px; background: var(--mc-bg-elevated); color: var(--mc-text-primary); cursor: pointer; font-family: inherit; text-align: left; }
.meta-icon-trigger:hover { border-color: var(--mc-primary); }
.meta-icon-preview { flex: none; width: 36px; height: 36px; border-radius: 10px; display: inline-flex; align-items: center; justify-content: center; font-size: 18px; font-weight: 700; color: #fff; }
.meta-icon-value { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 12px; color: var(--mc-text-secondary); font-family: monospace; }
.meta-icon-action { flex: none; font-size: 12px; color: var(--mc-primary); font-weight: 600; }
</style>
