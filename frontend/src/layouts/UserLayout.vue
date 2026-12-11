<script setup lang="ts">
import BrandLogo from '@/components/shared/BrandLogo.vue'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Bell,
  Bookmark,
  ChevronDown,
  ClipboardList,
  Coins,
  FileText,
  Flag,
  LogOut,
  Menu,
  MessageSquare,
  PenLine,
  Plus,
  Settings,
  ShieldCheck,
  UserRound,
  X
} from '@lucide/vue'
import { useSessionStore } from '@/stores/session'
import { useInboxStore } from '@/stores/inbox'
import { useChatConnection } from '@/stores/chat-connection'
import { useNotificationStore } from '@/stores/notification'
import { useAction, useRequest } from '@/composables/useRequest'
import { getPointAccount } from '@/api/account'
import type { Result } from '@/api/types'
import GlobalSearch from '@/components/shared/GlobalSearch.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const inbox = useInboxStore()
const notifications = useNotificationStore()
const chat = useChatConnection()
const mobileOpen = ref(false)
const headerElement = ref<HTMLElement>()
let headerObserver: ResizeObserver | undefined
onMounted(() => {
  headerObserver = new ResizeObserver(([entry]) => {
    if (entry) document.documentElement.style.setProperty('--header-offset', `${entry.target.getBoundingClientRect().height}px`)
  })
  if (headerElement.value) headerObserver.observe(headerElement.value)
})
onUnmounted(() => {
  headerObserver?.disconnect()
  document.documentElement.style.removeProperty('--header-offset')
})

watch(() => session.identity ? session.sessionVersion : undefined, (version, _, onCleanup) => {
  if (version === undefined) return
  notifications.connect()
  chat.connect()
  onCleanup(() => {
    notifications.stop()
    chat.stop()
  })
}, { immediate: true })

watch(() => route.fullPath, () => {
  mobileOpen.value = false
})

const { busy, run } = useAction()
const { data: points, load: loadPoints } = useRequest<Result<'account'>>()
watch(() => session.identity?.id, id => {
  points.value = undefined
  if (id) void loadPoints(getPointAccount)
}, { immediate: true })

const primaryLinks = [
  { name: 'home', label: '发现' }
] as const

const displayName = computed(() => {
  if (!session.identity) return ''
  return inbox.profile?.nickname?.trim() || (session.isAdmin ? '管理员' : '我的账户')
})

const workspaceActive = computed(() => {
  const name = String(route.name ?? '')
  return ['my-tasks', 'task-drafts', 'task-applications', 'my-fulfillments', 'fulfillment-detail', 'dispute-detail'].includes(name)
})

function isPrimaryActive(name: string) {
  const current = String(route.name ?? '')
  if (name === 'home') {
    return ['home', 'post-detail', 'post-publish', 'post-edit', 'my-posts', 'marked-posts', 'replied-posts'].includes(current)
  }
  return current === name
}

async function logout() {
  if (await run(session.logout, '已退出登录')) {
    mobileOpen.value = false
    await router.push('/')
  }
}

function handlePublish(command: string) {
  if (command === 'task' && router.hasRoute('task-publish')) void router.push({ name: 'task-publish' })
  if (command === 'post' && router.hasRoute('post-publish')) void router.push({ name: 'post-publish' })
}

function handleAccountCommand(command: string) {
  if (command === 'logout') {
    void logout()
    return
  }
  if (command === 'my-profile' && session.identity) {
    void router.push({ name: 'user-profile', params: { userId: session.identity.id } })
    return
  }
  if (router.hasRoute(command)) {
    void router.push({ name: command })
  }
}
</script>

<template>
  <div class="user-shell">
    <header ref="headerElement" class="site-header">
      <div class="site-header__inner">
        <div class="site-header__left">
          <router-link class="site-brand" to="/" aria-label="CampusBridge">
            <BrandLogo />
          </router-link>

          <nav class="main-nav" aria-label="主导航">
            <template v-for="item in primaryLinks" :key="item.name">
              <router-link
                v-if="router.hasRoute(item.name)"
                :to="{ name: item.name }"
                class="main-nav__link"
                :class="{ 'is-active': isPrimaryActive(item.name) }"
              >
                {{ item.label }}
              </router-link>
            </template>
            <router-link
              v-if="router.hasRoute('my-tasks')"
              :to="{ name: 'my-fulfillments' }"
              class="main-nav__link"
              :class="{ 'is-active': workspaceActive }"
            >
              我的任务
            </router-link>
          </nav>
        </div>

        <GlobalSearch class="site-header__search" />

        <nav class="site-header__right" aria-label="个人导航">
          <el-dropdown
            v-if="router.hasRoute('task-publish') || router.hasRoute('post-publish')"
            trigger="click"
            placement="bottom-end"
            @command="handlePublish"
          >
            <button type="button" class="publish-cta quiet-control">
              <Plus :size="15" aria-hidden="true" /> 发布
              <ChevronDown :size="13" class="publish-cta__caret" aria-hidden="true" />
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-if="router.hasRoute('task-publish')" command="task">
                  <ClipboardList :size="14" class="menu-icon" aria-hidden="true" />
                  发布互助任务
                </el-dropdown-item>
                <el-dropdown-item v-if="router.hasRoute('post-publish')" command="post">
                  <PenLine :size="14" class="menu-icon" aria-hidden="true" />
                  发布动态
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <template v-if="session.identity">
            <router-link
              v-if="router.hasRoute('points')"
              :to="{ name: 'points' }"
              class="points-nav-link"
              :class="{ 'is-active': route.name === 'points' }"
              :aria-label="points?.checkedInToday ? `积分 ${points.balance}，今天已签到` : `积分 ${points?.balance ?? 0}`"
              title="积分账户与每日签到"
            >
              <Coins :size="15" aria-hidden="true" />
              <span class="tabular">{{ points?.balance ?? 0 }}</span>
            </router-link>

            <router-link
              v-if="router.hasRoute('conversations')"
              :to="{ name: 'conversations' }"
              class="icon-nav-btn"
              :class="{ 'is-active': String(route.name ?? '').startsWith('conversation') }"
              :aria-label="inbox.messages ? '私聊，' + inbox.messages + ' 条未读' : '私聊'"
              title="私聊"
            >
              <MessageSquare :size="17" aria-hidden="true" />
              <span v-if="inbox.messages" class="icon-nav-btn__badge tabular">{{ inbox.messages > 99 ? '99+' : inbox.messages }}</span>
            </router-link>

            <router-link
              v-if="router.hasRoute('notifications')"
              :to="{ name: 'notifications' }"
              class="icon-nav-btn"
              :class="{ 'is-active': route.name === 'notifications' }"
              :aria-label="inbox.notifications ? '通知，' + inbox.notifications + ' 条未读' : '通知'"
              title="通知"
            >
              <Bell :size="17" aria-hidden="true" />
              <span v-if="inbox.notifications" class="icon-nav-btn__badge tabular">{{ inbox.notifications > 99 ? '99+' : inbox.notifications }}</span>
            </router-link>

            <el-dropdown trigger="click" placement="bottom-end" @command="handleAccountCommand">
              <button type="button" class="account-trigger" :disabled="busy" aria-label="个人菜单">
                <UserAvatar :src="inbox.profile?.avatarUrl" :name="displayName" size="xs" />
                <span class="account-trigger__name">{{ displayName }}</span>
                <ChevronDown :size="14" class="account-trigger__caret" aria-hidden="true" />
              </button>
              <template #dropdown>
                <div class="account-menu-head">
                  <UserAvatar :src="inbox.profile?.avatarUrl" :name="displayName" size="sm" />
                  <div class="account-menu-head__info">
                    <strong>{{ displayName }}</strong>
                    <span class="account-menu-head__meta">
                      {{ session.isAdmin ? '管理员' : session.identity.verified ? '已校园实名' : '未实名认证' }}
                    </span>
                  </div>
                </div>
                <el-dropdown-menu>
                  <el-dropdown-item v-if="router.hasRoute('user-profile')" command="my-profile">
                    <UserRound :size="14" class="menu-icon" aria-hidden="true" />
                    个人主页
                  </el-dropdown-item>
                  <el-dropdown-item v-if="router.hasRoute('my-posts')" command="my-posts" divided>
                    <FileText :size="14" class="menu-icon" aria-hidden="true" />
                    我的帖子
                  </el-dropdown-item>
                  <el-dropdown-item v-if="router.hasRoute('marked-posts')" command="marked-posts">
                    <Bookmark :size="14" class="menu-icon" aria-hidden="true" />
                    我收藏的
                  </el-dropdown-item>
                  <el-dropdown-item v-if="router.hasRoute('reports')" command="reports">
                    <Flag :size="14" class="menu-icon" aria-hidden="true" />
                    我的举报
                  </el-dropdown-item>
                  <el-dropdown-item v-if="router.hasRoute('account')" command="account" divided>
                    <Settings :size="14" class="menu-icon" aria-hidden="true" />
                    账户设置
                  </el-dropdown-item>
                  <el-dropdown-item v-if="session.isAdmin && router.hasRoute('admin-dashboard')" command="admin-dashboard" divided>
                    <ShieldCheck :size="14" class="menu-icon" aria-hidden="true" />
                    进入管理后台
                  </el-dropdown-item>
                  <el-dropdown-item command="logout" divided>
                    <LogOut :size="14" class="menu-icon" aria-hidden="true" />
                    退出登录
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>

          <template v-else-if="router.hasRoute('login') && route.name !== 'login'">
            <router-link class="login-cta" :to="{ name: 'login', query: { redirect: route.fullPath } }">登录</router-link>
          </template>

          <button
            type="button"
            class="mobile-menu-btn"
            :aria-expanded="mobileOpen"
            aria-label="打开导航菜单"
            @click="mobileOpen = !mobileOpen"
          >
            <X v-if="mobileOpen" :size="18" aria-hidden="true" />
            <Menu v-else :size="18" aria-hidden="true" />
          </button>
        </nav>
      </div>

      <div v-if="mobileOpen" class="mobile-nav-panel">
        <div class="mobile-nav-links">
          <div class="mobile-nav-primary">
            <template v-for="item in primaryLinks" :key="item.name">
              <router-link
                v-if="router.hasRoute(item.name)"
                :to="{ name: item.name }"
                class="mobile-nav-link"
                :class="{ 'is-active': isPrimaryActive(item.name) }"
              >
                {{ item.label }}
              </router-link>
            </template>
            <router-link
              v-if="router.hasRoute('my-tasks')"
              :to="{ name: 'my-fulfillments' }"
              class="mobile-nav-link"
              :class="{ 'is-active': workspaceActive }"
            >
              我的任务
            </router-link>
            <router-link
              v-if="router.hasRoute('task-publish')"
              :to="{ name: 'task-publish' }"
              class="mobile-nav-link"
            >
              发布互助任务
            </router-link>
            <router-link
              v-if="router.hasRoute('post-publish')"
              :to="{ name: 'post-publish' }"
              class="mobile-nav-link"
            >
              发布动态
            </router-link>
          </div>
        </div>
      </div>
    </header>

    <main class="app-main">
      <router-view :key="route.meta.auth ? session.sessionVersion : undefined" />
    </main>
  </div>
</template>

<style scoped>
.user-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.site-header {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--color-shell);
  backdrop-filter: var(--shell-blur);
  border-bottom: var(--shell-border);
}

.site-header__inner {
  /* 与 .app-main 的纸面同宽，顶栏内容与版心左右对齐 */
  width: min(100% - 32px, var(--layout-max));
  min-height: var(--header-height);
  margin-inline: auto;
  padding: 0 clamp(16px, 3vw, 28px);
  display: grid;
  grid-template-columns: auto minmax(140px, 1fr) auto;
  align-items: center;
  gap: clamp(12px, 2.2vw, 30px);
}

.site-header__search { justify-self: center; }

.site-header__left {
  display: flex;
  align-items: center;
  gap: clamp(14px, 2vw, 28px);
  min-height: var(--header-height);
  min-width: 0;
}

.site-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.main-nav {
  display: flex;
  align-items: center;
  gap: 4px;
}

.main-nav__link {
  position: relative;
  padding: 8px clamp(8px, 0.9vw, 14px);
  white-space: nowrap;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  border-radius: var(--radius-control);
  transition: color var(--transition-fast), background-color var(--transition-fast), border-color var(--transition-fast);
}

.main-nav__link:hover {
  color: var(--color-text);
  background: var(--color-surface-hover);
}

.main-nav__link.is-active {
  color: var(--color-brand);
  font-weight: 700;
}

.publish-cta {
  height: 32px;
  min-height: 32px;
  padding: 0 12px;
  white-space: nowrap;
  color: var(--color-brand);
  border-color: var(--color-brand-border);
  background: var(--color-surface);
  font-weight: 600;
}

.publish-cta:hover {
  background: var(--color-brand);
  border-color: var(--color-brand);
  color: var(--color-text-on-primary);
}

.login-cta {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 32px;
  padding: 0 14px;
  border-radius: var(--radius-control);
  border: 1px solid var(--color-brand);
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  font-size: var(--font-size-sm);
  font-weight: 600;
  white-space: nowrap;
  transition: background-color var(--transition-fast), border-color var(--transition-fast), opacity var(--transition-fast);
}

.login-cta:hover {
  background: var(--color-brand-hover);
  border-color: var(--color-brand-hover);
  color: var(--color-text-on-primary);
}

.site-header__right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.icon-nav-btn {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 32px;
  color: var(--color-text-secondary);
  background: var(--color-surface);
  border: 1px solid var(--control-border);
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast), color var(--transition-fast),
    border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.icon-nav-btn:hover {
  background: var(--color-surface-hover);
  border-color: var(--control-border-hover);
  color: var(--color-brand);
}

.icon-nav-btn.is-active {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  border-color: var(--color-brand-border);
}

.points-nav-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 32px;
  padding: 0 10px;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text-secondary);
  background: var(--color-surface);
  border: 1px solid var(--control-border);
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast), color var(--transition-fast),
    border-color var(--transition-fast);
}

.points-nav-link:hover {
  background: var(--color-surface-hover);
  border-color: var(--control-border-hover);
  color: var(--color-brand);
}

.points-nav-link.is-active {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  border-color: var(--color-brand-border);
}

.icon-nav-btn__badge {
  position: absolute;
  top: -4px;
  right: -4px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 0.65rem;
  font-weight: 700;
  background: var(--color-danger);
  color: var(--color-text-on-primary);
  border-radius: var(--radius-badge);
  border: 1.5px solid var(--color-surface);
}

.account-trigger {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 32px;
  padding: 0 10px 0 5px;
  background: var(--color-surface);
  color: var(--color-text);
  border: 1px solid var(--control-border);
  border-radius: var(--radius-trigger);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: background-color var(--transition-fast), border-color var(--transition-fast);
}

.account-trigger:hover {
  background: var(--color-surface-hover);
  border-color: var(--control-border-hover);
}

.account-trigger__name {
  max-width: 96px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.account-trigger__caret {
  color: var(--color-text-muted);
}

.account-menu-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  border-bottom: 1px solid var(--color-border-soft);
  min-width: 188px;
}

.account-menu-head__info {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.account-menu-head__info strong {
  font-size: var(--font-size-sm);
  color: var(--color-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.account-menu-head__meta {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.menu-icon {
  margin-right: 8px;
  color: var(--color-text-muted);
}

.mobile-menu-btn {
  display: none;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 32px;
  background: var(--color-surface);
  border: 1px solid var(--control-border);
  border-radius: var(--radius-control);
  color: var(--color-text);
}

.mobile-nav-panel {
  display: none;
  border-top: 1px solid var(--color-border-soft);
  background: var(--color-surface);
  padding: 10px 16px 14px;
}

.mobile-nav-links,
.mobile-nav-primary {
  display: grid;
  gap: 4px;
}

.mobile-nav-primary {
  display: none;
}

.mobile-nav-link {
  padding: 10px 12px;
  border-radius: var(--radius-control);
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
}

.mobile-nav-link.is-active {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  font-weight: 600;
}

.mobile-nav-link--primary {
  margin-top: 4px;
  text-align: center;
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  font-weight: 600;
}

@media (max-width: 1120px) {
  .account-trigger__name, .account-trigger__caret { display: none; }
  .account-trigger { padding: 4px; }
  .mobile-menu-btn { display: inline-flex; }
  .mobile-nav-panel { display: block; }
}
@media (max-width: 900px) {
  .main-nav, .publish-cta { display: none; }
  .mobile-nav-primary { display: grid; }
}
@media (max-width: 540px) {
  .site-header__inner {
    grid-template-columns: minmax(0, 1fr) auto;
    row-gap: 6px;
    padding-block: 9px;
    column-gap: 10px;
  }
  .site-brand { --brand-wordmark-display: none; }
  .points-nav-link { padding: 0 8px; }
  .site-header__search { grid-row: 2; grid-column: 1 / -1; max-width: none; }
  .site-header__right { grid-row: 1; grid-column: 2; gap: 6px; }
}
@media (max-width: 345px) {
  .site-brand { --brand-wordmark-display: none; }
}
</style>
