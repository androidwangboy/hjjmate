<template>
  <div class="app-layout" :class="{ 'has-wallpaper': themeStore.hasWallpaper }">
    <!-- 修改人:祝奔；时间：2026-11-26T18:10:47+08:00；修改原因/内容：在主布局底层插入壁纸与自适应对比遮罩层；代码来源：AI生成 -->
    <div v-if="themeStore.hasWallpaper" class="app-wallpaper-layer" aria-hidden="true">
      <div class="app-wallpaper-img" :style="{ backgroundImage: `url('${themeStore.resolvedWallpaperUrl}')` }"></div>
      <div class="app-wallpaper-scrim"></div>
    </div>

    <!-- 移动端背景遮罩 -->
    <Transition name="fade">
      <div v-if="isMobile && mobileMenuOpen" class="sidebar-backdrop" @click="mobileMenuOpen = false"></div>
    </Transition>

    <!-- 左侧导航栏 -->
    <aside class="sidebar" :class="{ collapsed: sidebarCollapsed && !isMobile, 'mobile-open': mobileMenuOpen }">
      <!-- Logo -->
      <div class="sidebar-logo">
        <div class="logo-icon">
          <img :src="appLogo" alt="HUJIA Mate" class="logo-img" />
        </div>
        <transition name="fade">
          <div v-if="!effectiveCollapsed" class="logo-text">
            <span class="logo-name">HUJIA&nbsp;<span class="logo-name-highlight">Mate</span></span>
            <!-- 修改人:祝奔；时间：2026-11-26T18:10:47+08:00；修改原因/内容：将侧边栏副标由AI数智协同改为医护AI助手；代码来源：AI生成 -->
            <span class="logo-tagline">{{ t('app.tagline') }}</span>
          </div>
        </transition>
        <button
          class="collapse-btn"
          :title="sidebarToggleLabel"
          :aria-label="sidebarToggleLabel"
          @click="toggleSidebar"
        >
          <svg v-if="!effectiveCollapsed" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <polyline points="15 18 9 12 15 6"/>
          </svg>
          <svg v-else width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <polyline points="9 18 15 12 9 6"/>
          </svg>
        </button>
      </div>

      <!-- 工作区切换 -->
      <WorkspaceSwitcher :collapsed="effectiveCollapsed" />

      <!-- 导航菜单 -->
      <nav class="sidebar-nav">
        <template v-for="group in navGroups" :key="group.key">
          <div class="nav-group">
            <div v-if="!effectiveCollapsed" class="nav-group-title">{{ group.label }}</div>
            <McTooltip
              v-for="item in group.items"
              :key="item.path"
              :content="item.tooltip || item.label"
              placement="right"
              :disabled="!effectiveCollapsed"
            >
              <router-link
                :to="item.path"
                class="nav-item"
                :class="{ active: isNavItemActive(item) }"
                :title="effectiveCollapsed ? '' : (item.tooltip || '')"
                @click="onNavClick"
              >
                <span class="nav-icon" v-html="item.icon"></span>
                <span v-if="!effectiveCollapsed" class="nav-label">{{ item.label }}</span>
                <NavBadge
                  v-if="item.path === '/agents' && isAdminRole"
                  :dot="liveAlertActive"
                  tone="warning"
                  :collapsed="effectiveCollapsed"
                  :title="t('live.attention')"
                />
                <NavBadge
                  v-else-if="item.path === '/security' && isAdminRole"
                  :count="pendingApprovals"
                  tone="urgent"
                  :collapsed="effectiveCollapsed"
                  :title="t('notifications.pendingApprovals', { n: pendingApprovals })"
                />
                <NavBadge
                  v-else-if="item.path === '/wiki' && isAdminRole"
                  :count="failedWikiJobs"
                  tone="warning"
                  :collapsed="effectiveCollapsed"
                  :title="t('notifications.failedWikiJobs', { n: failedWikiJobs })"
                />
              </router-link>
            </McTooltip>
          </div>
        </template>
      </nav>

      <!-- 底部 -->
      <div class="sidebar-footer">
        <template v-if="!sidebarCollapsed || isMobile">
          <!--
            Status row: two side-by-side status cards. Doctor health on the left
            stays always visible; the auto-approve chip on the right only renders
            when at least one grant is active. When the chip is hidden, flex
            naturally lets the doctor card expand to full width again — so the
            row never wastes vertical space the way a stacked banner did.
          -->
          <div class="footer-status-row">
            <button
              class="health-indicator"
              :class="[healthStatus, { 'is-half': autoApproveSummary && autoApproveSummary.count > 0 }]"
              @click="showDoctor = true"
              :title="t('doctor.title')"
            >
              <span class="health-dot"></span>
              <span class="health-label">{{ t('doctor.title') }}</span>
            </button>
            <button
              v-if="autoApproveSummary && autoApproveSummary.count > 0"
              class="auto-approve-chip"
              @click="goAutoApproveSettings"
              :title="t('approval.grant.title')"
            >
              <span class="auto-approve-chip__dot"></span>
              <el-icon :size="13"><Unlock /></el-icon>
              <span class="auto-approve-chip__label">{{ t('approval.grant.chipShort', { count: autoApproveSummary.count }) }}</span>
            </button>
          </div>

          <div class="user-info">
            <div class="user-avatar">{{ userInitial }}</div>
            <div class="user-detail">
              <div class="user-name">{{ username }}</div>
              <div class="user-role">{{ roleLabel }}</div>
            </div>
            <!-- 修改人:祝奔；时间：2026-11-26T18:10:47+08:00；修改原因/内容：在左侧边栏底部用户区新增快捷换肤抽屉入口按钮；代码来源：AI生成 -->
            <button
              class="appearance-btn"
              :class="{ active: themeStore.drawerOpen }"
              :title="t('appearance.title')"
              :aria-label="t('appearance.title')"
              @click="themeStore.openDrawer()"
            >
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                <circle cx="13.5" cy="6.5" r=".5" fill="currentColor" />
                <circle cx="17.5" cy="10.5" r=".5" fill="currentColor" />
                <circle cx="8.5" cy="7.5" r=".5" fill="currentColor" />
                <circle cx="6.5" cy="12.5" r=".5" fill="currentColor" />
                <path d="M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10c.926 0 1.648-.746 1.648-1.688 0-.437-.18-.835-.437-1.125-.29-.289-.438-.652-.438-1.125a1.64 1.64 0 0 1 1.668-1.668h1.996c3.051 0 5.555-2.503 5.555-5.554C21.965 6.012 17.461 2 12 2z" />
              </svg>
            </button>
            <button class="change-password-btn" @click="showChangePassword = true" :title="t('auth.changePassword')">
              <el-icon :size="16"><Key /></el-icon>
            </button>
            <button class="logout-btn" @click="logout" :title="t('nav.logout')">
              <el-icon :size="16"><SwitchButton /></el-icon>
            </button>
          </div>

        </template>

        <template v-else>
          <div class="collapsed-footer-actions">
            <button
              class="footer-icon-btn"
              :class="{ 'footer-icon-btn--accent': themeStore.drawerOpen }"
              :title="t('appearance.title')"
              :aria-label="t('appearance.title')"
              @click="themeStore.openDrawer()"
            >
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                <circle cx="13.5" cy="6.5" r=".5" fill="currentColor" />
                <circle cx="17.5" cy="10.5" r=".5" fill="currentColor" />
                <circle cx="8.5" cy="7.5" r=".5" fill="currentColor" />
                <circle cx="6.5" cy="12.5" r=".5" fill="currentColor" />
                <path d="M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10c.926 0 1.648-.746 1.648-1.688 0-.437-.18-.835-.437-1.125-.29-.289-.438-.652-.438-1.125a1.64 1.64 0 0 1 1.668-1.668h1.996c3.051 0 5.555-2.503 5.555-5.554C21.965 6.012 17.461 2 12 2z" />
              </svg>
            </button>
            <button class="footer-icon-btn" :class="healthStatus" @click="showDoctor = true" :title="t('doctor.title')">
              <span class="health-dot"></span>
            </button>
            <button class="footer-icon-btn" :title="t('nav.logout')" @click="logout">
              <el-icon :size="16"><SwitchButton /></el-icon>
            </button>
          </div>
        </template>
      </div>
    </aside>

    <!-- 主内容区 -->
    <main class="main-content">
      <!-- 移动端顶部栏 -->
      <div v-if="isMobile" class="mobile-topbar">
        <button class="mobile-menu-btn" @click="mobileMenuOpen = true" :title="t('common.expandSidebar')">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <line x1="3" y1="6" x2="21" y2="6"/>
            <line x1="3" y1="12" x2="21" y2="12"/>
            <line x1="3" y1="18" x2="21" y2="18"/>
          </svg>
        </button>
        <!-- 修改人:祝奔；时间：2026-11-26T18:10:47+08:00；修改原因/内容：修正移动端顶栏品牌名称为HUJIA Mate；代码来源：AI生成 -->
        <span class="mobile-topbar-title">HUJIA&nbsp;<span class="logo-name-highlight">Mate</span></span>
      </div>
      <div class="main-content__body">
        <Transition name="route-loading-fade">
          <div v-if="globalLoading.isRouteLoading" class="route-loading-overlay" aria-hidden="true">
            <RouteSkeleton />
          </div>
        </Transition>
        <div class="route-content" :class="{ 'route-content--loading': globalLoading.isRouteLoading }" :aria-busy="globalLoading.isRouteLoading">
          <router-view v-slot="{ Component, route }">
            <keep-alive>
              <component :is="Component" :key="`${workspaceRouteKey}:${route.path}`" v-if="route.meta?.keepAlive" />
            </keep-alive>
            <component :is="Component" :key="`${workspaceRouteKey}:${route.path}`" v-if="!route.meta?.keepAlive" />
          </router-view>
        </div>
      </div>
    </main>

    <OnboardingWizard v-if="showOnboarding" @close="showOnboarding = false" />
    <DoctorDrawer :visible="showDoctor" @close="showDoctor = false" @status="onHealthStatus" />

    <ChangePasswordDialog v-model:visible="showChangePassword" />
    <!-- 修改人:祝奔；时间：2026-11-26T18:10:47+08:00；修改原因/内容：挂载全局外观与皮肤设置抽屉组件；代码来源：AI生成 -->
    <AppearanceDrawer />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { warmRouteChunks } from '@/router'
import { useIsMobile, useMediaQuery } from '@/composables/useBreakpoint'
import { useI18n } from 'vue-i18n'
import { useThemeStore } from '@/stores/useThemeStore'
import { version as appVersion } from '../../../package.json'
import type { ThemeMode } from '@/stores/useThemeStore'
import { http, settingsApi, setupApi, approvalApi } from '@/api/index'
import { appLogo } from '@/utils/appPaths'
import type { ActiveGrantsSummary } from '@/types'
import OnboardingWizard from '@/views/Onboarding/OnboardingWizard.vue'
import DoctorDrawer from '@/views/Doctor/DoctorDrawer.vue'
import WorkspaceSwitcher from '@/components/workspace/WorkspaceSwitcher.vue'
import NavBadge from '@/components/common/NavBadge.vue'
import McTooltip from '@/components/common/McTooltip.vue'
import { useNotificationCenter } from '@/composables/useNotificationCenter'
import { useWorkspaceStore } from '@/stores/useWorkspaceStore'
import { SwitchButton, Key, Unlock } from '@element-plus/icons-vue'
import ChangePasswordDialog from '@/components/ChangePasswordDialog.vue'
import RouteSkeleton from '@/components/common/RouteSkeleton.vue'
// 修改人:祝奔；时间：2026-11-26T18:10:47+08:00；修改原因/内容：引入AppearanceDrawer并接入themeStore管理壁纸与外观抽屉状态；代码来源：AI生成
import AppearanceDrawer from '@/components/common/AppearanceDrawer.vue'
import { useGlobalLoadingStore } from '@/stores/useGlobalLoadingStore'

const router = useRouter()
const route = useRoute()
const { t } = useI18n()
const workspaceStore = useWorkspaceStore()
const globalLoading = useGlobalLoadingStore()
const themeStore = useThemeStore()
const sidebarCollapsed = ref(localStorage.getItem('mc-sidebar-collapsed') === 'true')
const footerPanelOpen = ref(false)

// Workspace 切换时通过 key 变化让 router-view 重新挂载，避免 hard reload 破坏运行状态
const workspaceRouteKey = computed(() => `ws-${workspaceStore.currentWorkspaceId ?? 'none'}`)
const showOnboarding = ref(false)
const showDoctor = ref(false)
const healthStatus = ref('unknown')

function onHealthStatus(status: string) {
  healthStatus.value = status
}

async function fetchHealthStatus() {
  try {
    const res: any = await http.get('/system/health')
    const data = res?.data || res
    healthStatus.value = data?.overall || 'healthy'
  } catch {
    healthStatus.value = 'unknown'
  }
}

// Active auto-approve grants summary — drives the red "auto-approve active (N)"
// chip in the sidebar footer. Red (not green) is intentional: this is a
// security-reducing setting and the UI should keep reminding the user it's on.
const autoApproveSummary = ref<ActiveGrantsSummary | null>(null)
async function fetchAutoApproveSummary() {
  try {
    const res: any = await approvalApi.activeSummary()
    autoApproveSummary.value = res?.data || res
  } catch {
    autoApproveSummary.value = null
  }
}
function goAutoApproveSettings() {
  router.push('/security/auto-approve')
}

// Sidebar attention signals — admin-only. Both `/agents` (stuck agents in the
// Live view) and `/security` (pending approvals) read from a shared 15s poller
// so multiple consumers don't multiply HTTP traffic.
const isAdminRole = computed(() => (localStorage.getItem('role') || 'user') === 'admin')
const { stuckAgents, pendingApprovals, failedWikiJobs } = useNotificationCenter()
const liveAlertActive = computed(() => isAdminRole.value && stuckAgents.value > 0)

// 移动端状态
const mobileMenuOpen = ref(false)
const userExplicitCollapse = ref(localStorage.getItem('mc-sidebar-collapsed') === 'true')

const isMobile = useIsMobile()
// 中等屏幕自动折叠（≤1024px）
const compactViewport = useMediaQuery('(max-width: 1024px)')

// Mobile breakpoint side effects: close the drawer / footer panel when the
// layout flips between mobile and desktop.
watch(isMobile, (mobile) => {
  if (!mobile) mobileMenuOpen.value = false
  if (mobile) footerPanelOpen.value = false
})

// Auto-collapse the sidebar on narrow desktop unless the user set it explicitly.
watch(compactViewport, (compact) => {
  if (!userExplicitCollapse.value) sidebarCollapsed.value = compact
}, { immediate: true })

onMounted(async () => {
  // 异步恢复 IndexedDB 中存储的自定义壁纸
  themeStore.initWallpaper()
  // Check onboarding status
  if (!localStorage.getItem('mc-onboarding-done')) {
    try {
      const res: any = await setupApi.onboardingStatus()
      if (res?.data && !res.data.hasDefaultModel) {
        showOnboarding.value = true
      }
    } catch {
      // If endpoint doesn't exist yet, skip onboarding
    }
  }

  // Fetch initial health status for sidebar indicator
  fetchHealthStatus()
  // Auto-approve chip count. Cheap query (single SELECT COUNT) so we just
  // fetch on mount and on workspace switch (handled by router-view key change
  // which re-mounts the route subtree).
  fetchAutoApproveSummary()
  // Sidebar attention counts (live / security) are driven by
  // useNotificationCenter — it polls when admins are mounted.

  // Warm every lazy route chunk into the browser cache while the tab is
  // idle, so sidebar navigation never depends on a live chunk fetch while an
  // agent run keeps the backend busy (issue #515).
  warmRouteChunks()
})

function onNavClick() {
  if (isMobile.value) mobileMenuOpen.value = false
}

const username = computed(() => localStorage.getItem('username') || 'User')
const role = computed(() => localStorage.getItem('role') || 'user')
const userInitial = computed(() => username.value.charAt(0).toUpperCase())
const roleLabel = computed(() => role.value === 'admin' ? t('nav.roleAdmin') : t('nav.roleUser'))
const effectiveCollapsed = computed(() => sidebarCollapsed.value && !isMobile.value)
const sidebarToggleLabel = computed(() => sidebarCollapsed.value ? t('common.expandSidebar') : t('common.collapseSidebar'))

// Capability-gated nav. Each item declares a capability or globalAdmin flag;
// useWorkspaceStore.can() decides visibility from the backend access set so
// the sidebar can't drift from the route guard or controller annotations.
type NavItem = {
  path: string
  label: string
  icon: string
  tooltip?: string
  requiredCapability?:
    | 'chat'
    | 'view:wiki'
    | 'view:memory'
    | 'view:dashboard'
    | 'manage:wiki'
    | 'manage:agents'
    | 'manage:skills'
    | 'manage:channels'
    | 'manage:models'
    | 'manage:security'
    | 'manage:settings'
  globalAdmin?: boolean
}

function filterNav(items: NavItem[]): NavItem[] {
  // Default deny while access is still loading — render an empty group rather
  // than flashing the full menu before refreshAccess() returns.
  if (!workspaceStore.accessLoaded) return []
  return items.filter((item) => {
    if (item.globalAdmin) return workspaceStore.isGlobalAdmin
    if (item.requiredCapability && !workspaceStore.can(item.requiredCapability as never)) return false
    return true
  })
}

const navGroups = computed(() => [
  {
    key: 'core',
    label: t('nav.core'),
    items: filterNav([
      {
        path: '/dashboard',
        label: t('nav.dashboard', 'Dashboard'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/></svg>`,
        requiredCapability: 'view:dashboard',
      },
      {
        path: '/chat',
        label: t('nav.chat'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>`,
        requiredCapability: 'chat',
      },
      {
        path: '/agents',
        label: t('nav.agents'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="8" r="4"/><path d="M20 21a8 8 0 1 0-16 0"/></svg>`,
        requiredCapability: 'manage:agents',
      },
      {
        path: '/teams',
        label: t('nav.teams'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>`,
        requiredCapability: 'manage:agents',
      },
      {
        path: '/wiki',
        label: t('nav.wiki'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/><line x1="8" y1="7" x2="16" y2="7"/><line x1="8" y1="11" x2="14" y2="11"/></svg>`,
        requiredCapability: 'view:wiki',
      },
      {
        path: '/memory',
        label: t('nav.memory'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2a4 4 0 0 1 4 4v2a4 4 0 0 1-8 0V6a4 4 0 0 1 4-4z"/><path d="M16 14H8a4 4 0 0 0-4 4v2h16v-2a4 4 0 0 0-4-4z"/><line x1="12" y1="11" x2="12" y2="14"/></svg>`,
        requiredCapability: 'view:memory',
      },
      {
        // 调度中心：从设置提升到核心导航（顶层 /scheduler）
        path: '/scheduler',
        label: t('nav.scheduler'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>`,
        requiredCapability: 'manage:agents',
      },
      // 修改人:祝奔；时间：2026-12-09T05:54:36.305Z；修改原因/内容：第12步为 Dify 菜单增加前端灰度开关；代码来源：AI生成
      ...(import.meta.env.VITE_DIFY_WORKFLOW_ENABLED !== 'false' ? [{
        path: '/difyworkflow',
        label: t('nav.difyworkflow'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="9" width="6" height="6" rx="1"/><rect x="15" y="3" width="6" height="6" rx="1"/><rect x="15" y="15" width="6" height="6" rx="1"/><path d="M9 12h3v-6h3"/><path d="M12 12v6h3"/></svg>`,
        requiredCapability: 'manage:agents',
      }] : []),
      // 企业场景功能暂未启用
      // {
      //   path: '/enterprise',
      //   label: t('nav.enterprise'),
      //   icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 21h18"/><path d="M5 21V7l7-4 7 4v14"/><path d="M9 9h.01"/><path d="M9 12h.01"/><path d="M9 15h.01"/><path d="M9 18h.01"/><path d="M15 9h.01"/><path d="M15 12h.01"/><path d="M15 15h.01"/><path d="M15 18h.01"/></svg>`,
      //   requiredCapability: 'manage:agents',
      // },
    ] as NavItem[]),
  },
  {
    key: 'connect',
    label: t('nav.connect'),
    items: filterNav([
      {
        path: '/channels',
        label: t('nav.channels'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07A19.5 19.5 0 0 1 4.69 12a19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 3.6 1.18h3a2 2 0 0 1 2 1.72c.127.96.361 1.903.7 2.81a2 2 0 0 1-.45 2.11L7.91 8.73a16 16 0 0 0 6.29 6.29l1.62-1.62a2 2 0 0 1 2.11-.45c.907.339 1.85.573 2.81.7A2 2 0 0 1 22 16.92z"/></svg>`,
        requiredCapability: 'manage:channels',
      },
      {
        path: '/skills',
        label: t('nav.skills'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>`,
        requiredCapability: 'manage:skills',
      },
      // 内容日历功能暂未启用
      // {
      //   path: '/content-calendar',
      //   label: t('nav.contentCalendar'),
      //   icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>`,
      //   requiredCapability: 'manage:agents',
      // },
      // 插件已降级到 Settings ▸ 插件（旧 /plugins 由 router redirect 兼容）
      // RFC-090 Phase 4: Activity 提升到顶层
      {
        path: '/activity',
        label: t('nav.activity'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>`,
        requiredCapability: 'manage:security',
      },
    ] as NavItem[]),
  },
  {
    key: 'system',
    label: t('nav.system'),
    items: filterNav([
      {
        path: '/settings/models',
        label: t('nav.settings'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.07 4.93a10 10 0 0 1 0 14.14M4.93 4.93a10 10 0 0 0 0 14.14"/></svg>`,
        requiredCapability: 'manage:models',
      },
      {
        path: '/security',
        label: t('nav.security'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>`,
        requiredCapability: 'manage:security',
      },
      /*{
        path: '/docs',
        label: t('nav.docs'),
        icon: `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M2 3h6a4 4 0 0 1 4 4v14a3 3 0 0 0-3-3H2z"/><path d="M22 3h-6a4 4 0 0 0-4 4v14a3 3 0 0 1 3-3h7z"/></svg>`,
      },*/
    ] as NavItem[]),
  },
].filter((group) => group.items.length > 0))

function toggleSidebar() {
  sidebarCollapsed.value = !sidebarCollapsed.value
  userExplicitCollapse.value = sidebarCollapsed.value
  localStorage.setItem('mc-sidebar-collapsed', String(sidebarCollapsed.value))
  if (!sidebarCollapsed.value) {
    footerPanelOpen.value = false
  }
}

function isNavItemActive(item: { path: string; label: string }) {
  if (item.path.startsWith('/settings')) {
    return route.path.startsWith('/settings')
  }
  if (item.path === '/agents') {
    // 子路由（如 /agents/:id/context）也算在“专家”工作区内
    return route.path.startsWith('/agents')
  }
  if (item.path === '/security') {
    return route.path.startsWith('/security')
  }
  if (item.path === '/docs') {
    return route.path.startsWith('/docs')
  }
  return route.path === item.path
}

const showChangePassword = ref(false)

function logout() {
  localStorage.removeItem('token')
  localStorage.removeItem('username')
  localStorage.removeItem('role')
  // 刷新页面而非 router.push：确保 keepAlive 缓存的 ChatConsole、
  // 模块级变量（cachedAgents 等）全部清空，杜绝跨用户数据泄漏。
  // 部署在 /hjjmate context-path 下，登录页 URL 需要带此前缀。
  const ctxPath = import.meta.env.BASE_URL.length > 1 ? import.meta.env.BASE_URL.replace(/\/+$/, '') : ''
  window.location.href = `${ctxPath}/login`
}

watch(() => route.fullPath, () => {
  footerPanelOpen.value = false
  if (isMobile.value) mobileMenuOpen.value = false
})

watch(() => sidebarCollapsed.value, (collapsed) => {
  if (!collapsed) footerPanelOpen.value = false
})

watch(() => workspaceStore.currentWorkspaceId, () => {
  footerPanelOpen.value = false
})
</script>

<style scoped>
/* 修改人:祝奔；时间：2026-11-26T18:10:47+08:00；修改原因/内容：新增底层壁纸渲染图层、适配磨砂玻璃侧边栏并替换硬编码暖橙RGBA为皮肤RGB通道变量；代码来源：AI生成 */
.app-layout {
  display: flex;
  height: 100vh;
  background: var(--mc-bg);
  overflow: hidden;
  position: relative;
}

.app-wallpaper-layer {
  position: fixed;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  overflow: hidden;
}

.app-wallpaper-img {
  position: absolute;
  inset: -24px;
  background-size: cover;
  background-position: center;
  background-repeat: no-repeat;
  filter: blur(var(--mc-wallpaper-blur, 2px));
  transform: scale(1.03);
  transition: background-image 0.3s ease, filter 0.2s ease;
}

.app-wallpaper-scrim {
  position: absolute;
  inset: 0;
  background: rgba(var(--mc-scrim-rgb, 230, 242, 252), var(--mc-wallpaper-scrim-alpha, 0.18));
  transition: background-color 0.2s ease;
}

.app-layout.has-wallpaper {
  background: transparent;
}

.app-layout::before {
  content: '';
  position: absolute;
  inset: 0;
  background:
    radial-gradient(circle at top left, rgba(var(--mc-primary-rgb), 0.12), transparent 22%),
    radial-gradient(circle at bottom right, rgba(var(--mc-accent-rgb), 0.08), transparent 18%);
  pointer-events: none;
}

.app-layout.has-wallpaper::before {
  display: none;
}

/* ===== 侧边栏 ===== */
.sidebar {
  width: 236px;
  min-width: 236px;
  margin: 14px 0 14px 14px;
  background:
    linear-gradient(180deg, var(--mc-panel-top), var(--mc-panel-bottom));
  backdrop-filter: blur(var(--mc-glass-blur, 16px)) saturate(125%);
  -webkit-backdrop-filter: blur(var(--mc-glass-blur, 16px)) saturate(125%);
  border: 1px solid var(--mc-sidebar-border);
  border-radius: 28px;
  box-shadow: var(--mc-shadow-soft);
  display: flex;
  flex-direction: column;
  transition: width 0.2s ease, min-width 0.2s ease;
  overflow: hidden;
  position: relative;
  z-index: 1;
}

.sidebar.collapsed {
  width: 74px;
  min-width: 74px;
}

.sidebar::before {
  content: '';
  position: absolute;
  inset: 0;
  background: var(--mc-glow);
  pointer-events: none;
}

.sidebar-logo {
  display: flex;
  align-items: center;
  padding: 14px 14px 12px;
  border-bottom: 1px solid var(--mc-border-light);
  gap: 12px;
  min-height: 64px;
}

.sidebar.collapsed .sidebar-logo {
  flex-direction: column;
  justify-content: center;
  padding: 12px 10px;
  gap: 6px;
  min-height: 92px;
}

.logo-icon {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  overflow: hidden;
  background: linear-gradient(135deg, rgba(var(--mc-primary-rgb), 0.16), rgba(var(--mc-accent-rgb), 0.08));
  border: 1px solid rgba(var(--mc-primary-rgb), 0.14);
}

.logo-img {
  width: 34px;
  height: 34px;
  object-fit: contain;
  filter: drop-shadow(0 8px 18px rgba(var(--mc-primary-rgb), 0.22));
}

.logo-emoji { font-size: 16px; }

.logo-text { flex: 1; overflow: hidden; }

.logo-name {
  display: block;
  font-size: 16px;
  font-weight: 800;
  color: var(--mc-sidebar-logo-name);
  white-space: nowrap;
  letter-spacing: -0.03em;
}

.logo-name-highlight {
  color: var(--mc-primary);
}

.logo-tagline {
  display: block;
  font-size: 10px;
  color: var(--mc-text-tertiary);
  letter-spacing: 0.12em;
  white-space: nowrap;
}

.collapse-btn {
  width: 28px;
  height: 28px;
  border: 1px solid var(--mc-border-light);
  background: var(--mc-bg-muted);
  cursor: pointer;
  color: var(--mc-text-tertiary);
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  flex-shrink: 0;
  padding: 0;
  margin-left: auto;
}

.collapse-btn:hover {
  background: var(--mc-sidebar-hover);
  color: var(--mc-text-primary);
}

.sidebar.collapsed .collapse-btn {
  width: 32px;
  height: 32px;
  margin-left: 0;
  background: var(--mc-bg-sunken);
  border: 1px solid var(--mc-border-light);
  color: var(--mc-sidebar-text-active);
}

.sidebar.collapsed .collapse-btn:hover {
  background: var(--mc-sidebar-hover);
  border-color: var(--mc-border);
}

/* 导航 */
.sidebar-nav {
  flex: 1;
  overflow-y: auto;
  padding: 8px 0 4px;
  scrollbar-width: none;
}

.sidebar-nav::-webkit-scrollbar { width: 4px; }
.sidebar-nav::-webkit-scrollbar-thumb { background: var(--mc-border); border-radius: 2px; }
.sidebar-nav::-webkit-scrollbar { display: none; }

.nav-group { margin-bottom: 2px; }

.nav-group-title {
  padding: 8px 18px 4px;
  font-size: 10px;
  font-weight: 600;
  color: var(--mc-sidebar-group-title);
  text-transform: uppercase;
  letter-spacing: 0.1em;
  white-space: nowrap;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  color: var(--mc-sidebar-text);
  text-decoration: none;
  font-size: 13px;
  border-radius: 13px;
  margin: 2px 10px;
  transition: all 0.15s ease;
  white-space: nowrap;
  overflow: hidden;
  position: relative;
}

.nav-item:hover {
  background: var(--mc-sidebar-hover);
  color: var(--mc-text-primary);
}

.nav-item.active {
  background: var(--mc-sidebar-active);
  color: var(--mc-sidebar-text-active);
  font-weight: 600;
  box-shadow: inset 0 0 0 1px rgba(var(--mc-primary-rgb), 0.10);
}

/* Active indicator bar removed — active state uses bg color + font weight only */

/* Collapsed rail: the label is hidden, so center the lone icon on the
   sidebar's vertical axis instead of leaving it left-aligned by the
   nav-item's horizontal padding. */
.sidebar.collapsed .nav-item {
  justify-content: center;
  gap: 0;
}

.nav-icon { display: flex; align-items: center; flex-shrink: 0; }
.nav-label { overflow: hidden; text-overflow: ellipsis; }

/* 底部 */
.sidebar-footer {
  border-top: 1px solid var(--mc-border-light);
  padding: 10px 12px 12px;
  background: var(--mc-sidebar-footer-bg);
  backdrop-filter: blur(14px);
  position: relative;
}
/* Status row: doctor health + (optional) auto-approve chip side by side, so
   the footer never gives up a whole banner-row for a single state badge. When
   the chip is hidden, .health-indicator naturally expands back to full width. */
.footer-status-row {
  display: flex;
  gap: 8px;
  width: 100%;
  margin-bottom: 8px;
}
.health-indicator {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1 1 auto;
  min-width: 0;
  padding: 8px 10px;
  border: 1px solid var(--mc-border-light);
  background: var(--mc-bg-muted);
  border-radius: 12px;
  cursor: pointer;
  color: var(--mc-text-secondary);
  font-size: 12px;
}
.health-indicator:hover { background: var(--mc-bg-sunken); }
.health-indicator .health-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
/* When the chip is showing, the health card yields half of the row so the
   two states stay visually balanced. */
.health-indicator.is-half { flex: 1 1 50%; }

/*
  Auto-approve chip — persistent indicator that this workspace currently has
  at least one active auto-approve rule. Designed to be informative, not
  alarming: a soft danger-tinted pill with a steady pulse on the dot, sized
  to fit beside the doctor indicator on one row. Colors come from the
  mateclaw token system (`var(--mc-danger-*)`), so dark mode picks up the
  appropriate dim variants automatically.
*/
.auto-approve-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex: 1 1 50%;
  min-width: 0;
  padding: 8px 10px;
  border: 1px solid var(--mc-danger-border, rgba(192, 57, 43, 0.4));
  background: var(--mc-danger-bg, rgba(192, 57, 43, 0.12));
  color: var(--mc-danger, #C0392B);
  border-radius: 12px;
  cursor: pointer;
  font-size: 12px;
  font-weight: 600;
  line-height: 1.2;
  transition: background-color 0.15s, border-color 0.15s;
}
.auto-approve-chip:hover {
  background: var(--mc-danger-bg, rgba(192, 57, 43, 0.18));
  border-color: var(--mc-danger, #C0392B);
}
.auto-approve-chip__label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
/* Small live-status dot that gently pulses to suggest "this is active right
   now" without being aggressive about it. The animation pauses when the user
   prefers reduced motion. */
.auto-approve-chip__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--mc-danger, #C0392B);
  box-shadow: 0 0 0 0 var(--mc-danger, #C0392B);
  animation: auto-approve-pulse 2.4s ease-in-out infinite;
  flex-shrink: 0;
}
@keyframes auto-approve-pulse {
  0%   { box-shadow: 0 0 0 0 var(--mc-danger, #C0392B); opacity: 1; }
  60%  { box-shadow: 0 0 0 6px transparent; opacity: 0.6; }
  100% { box-shadow: 0 0 0 0 transparent; opacity: 1; }
}
@media (prefers-reduced-motion: reduce) {
  .auto-approve-chip__dot { animation: none; }
}
.health-dot { width: 8px; height: 8px; border-radius: 50%; flex-shrink: 0; }
.health-indicator.healthy .health-dot { background: var(--mc-success); }
.health-indicator.warning .health-dot { background: var(--mc-primary); }
.health-indicator.error .health-dot { background: var(--mc-danger); }
.health-indicator.unknown .health-dot { background: var(--mc-text-tertiary); }

.user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 9px;
  border-radius: 14px;
  background: var(--mc-bg-muted);
  border: 1px solid var(--mc-border-light);
}

.user-avatar {
  width: 30px;
  height: 30px;
  background: linear-gradient(135deg, var(--mc-primary), var(--mc-accent));
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
  font-size: 13px;
  font-weight: 600;
  flex-shrink: 0;
}

.user-detail { flex: 1; overflow: hidden; }

.user-name {
  font-size: 12px;
  font-weight: 500;
  color: var(--mc-text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.user-role { font-size: 10px; color: var(--mc-text-tertiary); }

.appearance-btn,
.change-password-btn,
.logout-btn {
  width: 26px;
  height: 26px;
  border: none;
  background: none;
  cursor: pointer;
  color: var(--mc-text-tertiary);
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 6px;
  padding: 0;
  flex-shrink: 0;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.appearance-btn:hover,
.appearance-btn.active,
.change-password-btn:hover {
  background: var(--mc-primary-bg);
  color: var(--mc-primary);
}

.logout-btn:hover {
  background: var(--mc-danger-bg);
  color: var(--mc-danger);
}

.collapsed-footer-actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
  align-items: center;
}

.footer-icon-btn {
  width: 42px;
  height: 42px;
  border-radius: 14px;
  border: 1px solid var(--mc-border-light);
  background: var(--mc-bg-muted);
  color: var(--mc-text-secondary);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.15s ease;
}

.footer-icon-btn:hover {
  background: var(--mc-bg-sunken);
  color: var(--mc-text-primary);
}

.footer-icon-btn.healthy .health-dot { background: var(--mc-success); }
.footer-icon-btn.warning .health-dot { background: var(--mc-primary); }
.footer-icon-btn.error .health-dot { background: var(--mc-danger); }
.footer-icon-btn.unknown .health-dot { background: var(--mc-text-tertiary); }

.footer-icon-btn--accent {
  color: var(--mc-primary);
  background: var(--mc-primary-bg);
  border-color: rgba(var(--mc-primary-rgb), 0.22);
}

/* ===== 主内容区 ===== */
.main-content {
  flex: 1;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  min-width: 0;
  position: relative;
  z-index: 1;
  padding: 14px 14px 14px 18px;
}

/* ===== 移动端元素（桌面端隐藏） ===== */
.sidebar-backdrop {
  display: none;
}

.mobile-topbar {
  display: none;
}

/* 动画 */
.fade-enter-active,
.fade-leave-active { transition: opacity 0.15s ease; }
.fade-enter-from,
.fade-leave-to { opacity: 0; }

/* ===== 移动端适配 ===== */
@media (max-width: 768px) {
  .sidebar {
    position: fixed;
    left: 0;
    top: 0;
    bottom: 0;
    z-index: 1000;
    width: 260px;
    min-width: 260px;
    margin: 10px;
    transform: translateX(-100%);
    transition: transform 0.25s ease;
    box-shadow: var(--mc-shadow-medium);
  }

  .sidebar.mobile-open {
    transform: translateX(0);
    box-shadow: 4px 0 24px rgba(0, 0, 0, 0.15);
  }

  .sidebar.collapsed {
    width: 260px;
    min-width: 260px;
  }

  .collapse-btn {
    display: none;
  }

  .sidebar-backdrop {
    display: block;
    position: fixed;
    inset: 0;
    z-index: 999;
    background: rgba(0, 0, 0, 0.3);
  }

  .mobile-topbar {
    display: flex;
    align-items: center;
    gap: 10px;
    margin: 0 0 12px;
    padding: 12px 14px;
    background: var(--mc-surface-overlay);
    border: 1px solid var(--mc-border);
    border-radius: 18px;
    box-shadow: var(--mc-shadow-soft);
    flex-shrink: 0;
  }

  .mobile-topbar-title {
    font-size: 16px;
    font-weight: 700;
    color: var(--mc-text-primary);
  }

  .mobile-menu-btn {
    width: 36px;
    height: 36px;
    border: 1px solid var(--mc-border);
    background: var(--mc-bg-elevated);
    border-radius: 8px;
    cursor: pointer;
    display: flex;
    align-items: center;
    justify-content: center;
    color: var(--mc-text-primary);
    flex-shrink: 0;
  }

  .mobile-menu-btn:hover {
    background: var(--mc-bg-sunken);
  }

  .sidebar-footer {
    background: transparent;
    backdrop-filter: none;
  }
}

@media (max-width: 480px) {
  .mobile-topbar {
    padding: 8px 10px;
    margin: 0 0 8px;
    border-radius: 12px;
    gap: 8px;
  }

  .mobile-topbar-title {
    font-size: 14px;
  }

  .mobile-menu-btn {
    width: 32px;
    height: 32px;
  }

  .main-content {
    padding: 8px;
  }
}

/* ===== Route loading overlay (A · 顶部进度+骨架) ===== */
.main-content__body {
  flex: 1;
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.route-loading-overlay {
  position: absolute;
  inset: 0;
  z-index: 5;
  background: var(--mc-chat-bg, #FAFAF8);
  overflow: auto;
  padding: 18px;
}
.route-content {
  flex: 1;
  min-height: 0;
  overflow: auto;
  transition: opacity 0.25s ease, filter 0.25s ease;
}
.route-content--loading {
  opacity: 0.55;
  filter: blur(0.4px);
  pointer-events: none;
}
.route-loading-fade-enter-active,
.route-loading-fade-leave-active {
  transition: opacity 0.25s ease;
}
.route-loading-fade-enter-from,
.route-loading-fade-leave-to {
  opacity: 0;
}
@media (prefers-reduced-motion: reduce) {
  .route-content,
  .route-loading-overlay,
  .route-loading-fade-enter-active,
  .route-loading-fade-leave-active {
    transition: none;
  }
  .route-content--loading {
    filter: none;
  }
}
</style>
