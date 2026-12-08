<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Bell,
  ChevronDown,
  Coins,
  Flag,
  LayoutGrid,
  LogOut,
  Menu,
  MessageSquare,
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
import { useAction } from '@/composables/useRequest'
import GlobalSearch from '@/components/shared/GlobalSearch.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import StyleSwitcher from '@/components/shared/StyleSwitcher.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const inbox = useInboxStore()
const notifications = useNotificationStore()
const chat = useChatConnection()
const mobileOpen = ref(false)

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

const primaryLinks = [
  { name: 'home', label: '发现' },
  { name: 'tasks', label: '任务大厅' },
  { name: 'posts', label: '校园社区' }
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
  if (name === 'home') return current === 'home'
  if (name === 'tasks') return ['tasks', 'task-detail', 'task-publish', 'task-draft-edit', 'task-repost'].includes(current)
  if (name === 'posts') return ['posts', 'post-detail', 'marked-posts', 'replied-posts'].includes(current)
  return current === name
}

async function logout() {
  if (await run(session.logout, '已退出登录')) {
    mobileOpen.value = false
    await router.push('/')
  }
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
    <header class="site-header">
      <div class="site-header__inner">
        <div class="site-header__left">
          <router-link class="site-brand" to="/" aria-label="CampusBridge">
            <span class="site-brand__mark" aria-hidden="true">
              <span class="site-brand__stamp mono">CB</span>
              <svg class="site-brand__svg" viewBox="0 0 28 28" width="28" height="28" fill="none">
                <rect width="28" height="28" rx="7" fill="currentColor" />
                <path d="M7.5 19.5V11.2L14 7.5L20.5 11.2V19.5" stroke="#fff" stroke-width="1.9" stroke-linejoin="round" />
                <path d="M11 19.5V14.8C11 13.4 12.3 12.3 14 12.3C15.7 12.3 17 13.4 17 14.8V19.5" stroke="#fff" stroke-width="1.9" stroke-linecap="round" />
              </svg>
            </span>
            <span class="site-brand__text">
              <span class="site-brand__name">CampusBridge</span>
              <span class="site-brand__sub">CAMPUS AID</span>
            </span>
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
              :to="{ name: 'my-tasks' }"
              class="main-nav__link"
              :class="{ 'is-active': workspaceActive }"
            >
              工作台
            </router-link>
          </nav>
        </div>

        <GlobalSearch class="site-header__search" />

        <nav class="site-header__right" aria-label="个人导航">
          <StyleSwitcher class="header-style-switcher" />
          <router-link v-if="router.hasRoute('task-publish')" :to="{ name: 'task-publish' }" class="publish-cta quiet-control">
            <Plus :size="15" aria-hidden="true" /> 发布任务
          </router-link>
          <template v-if="session.identity">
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
                  <el-dropdown-item v-if="router.hasRoute('my-tasks')" command="my-tasks">
                    <LayoutGrid :size="14" class="menu-icon" aria-hidden="true" />
                    任务工作台
                  </el-dropdown-item>
                  <el-dropdown-item v-if="router.hasRoute('points')" command="points">
                    <Coins :size="14" class="menu-icon" aria-hidden="true" />
                    积分账户
                  </el-dropdown-item>
                  <el-dropdown-item v-if="router.hasRoute('reports')" command="reports">
                    <Flag :size="14" class="menu-icon" aria-hidden="true" />
                    我的举报
                  </el-dropdown-item>
                  <el-dropdown-item v-if="router.hasRoute('account')" command="account">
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
            :to="{ name: 'my-tasks' }"
            class="mobile-nav-link"
            :class="{ 'is-active': workspaceActive }"
          >
            工作台
          </router-link>
          <router-link
            v-if="router.hasRoute('task-publish')"
            :to="{ name: 'task-publish' }"
            class="mobile-nav-link mobile-nav-link--primary"
          >
            发布互助任务
          </router-link>
          <div class="mobile-style-row">
            <span class="mobile-style-row__label">界面风格</span>
            <StyleSwitcher />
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
  width: min(100%, var(--layout-max));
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
  align-items: stretch;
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

.site-brand__mark {
  display: inline-flex;
  color: var(--color-brand);
}

.site-brand__stamp {
  display: none;
  width: 30px;
  height: 30px;
  align-items: center;
  justify-content: center;
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-sm);
  box-shadow: 2px 2px 0 var(--color-border-ink);
  font-size: 0.78rem;
  font-weight: 700;
  letter-spacing: 0.04em;
}

.site-brand__svg {
  display: block;
}

.site-brand__text {
  display: grid;
  line-height: 1.12;
}

.site-brand__name {
  font-size: 1.02rem;
  font-weight: 700;
  letter-spacing: -0.025em;
  color: var(--color-text);
}

.site-brand__sub {
  display: none;
  font-family: var(--font-mono);
  font-size: 0.62rem;
  font-weight: 600;
  letter-spacing: 0.12em;
  color: var(--color-text-muted);
}

:root[data-style='retro'] .site-brand__sub {
  display: block;
}

.main-nav {
  display: flex;
  align-items: center;
  gap: 4px;
}

:root[data-style='retro'] .main-nav {
  align-items: flex-end;
  gap: 2px;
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
  background: var(--color-surface-subtle);
}

.main-nav__link.is-active {
  color: var(--color-brand);
  font-weight: 700;
}

:root[data-style='modern'] .main-nav__link.is-active {
  background: transparent;
}

:root[data-style='modern'] .main-nav__link.is-active::after {
  content: '';
  position: absolute;
  left: 12px;
  right: 12px;
  bottom: -1px;
  height: 2px;
  border-radius: 2px;
  background: var(--color-brand);
}

:root[data-style='retro'] .site-brand__stamp { display: inline-flex; }
:root[data-style='retro'] .site-brand__svg { display: none; }

:root[data-style='retro'] .main-nav__link {
  padding: 10px clamp(10px, 1vw, 15px) 11px;
  border: 1px solid transparent;
  border-bottom: 0;
  border-radius: 5px 5px 0 0;
  margin-bottom: -1px;
}

:root[data-style='retro'] .main-nav__link:hover {
  background: rgba(255, 254, 251, 0.55);
  color: var(--color-text);
}

:root[data-style='retro'] .main-nav__link.is-active {
  background: var(--color-bg);
  border-color: var(--color-border-paper);
  color: var(--color-brand);
  padding-bottom: 12px;
}

.publish-cta {
  height: 32px;
  min-height: 32px;
  padding: 0 12px;
  white-space: nowrap;
  color: var(--color-brand);
  border-color: var(--color-brand-border);
  background: var(--color-brand-soft);
  font-weight: 600;
}

.publish-cta:hover {
  background: var(--color-brand);
  border-color: var(--color-brand);
  color: var(--color-text-on-primary);
}

:root[data-style='retro'] .publish-cta {
  border-radius: 3px;
  border: 1px solid #b8ab96;
  background: var(--color-surface);
  color: var(--color-brand);
}

:root[data-style='retro'] .publish-cta:hover {
  background: #f5efe3;
  border-color: var(--color-border-ink);
  color: var(--color-brand);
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

:root[data-style='retro'] .login-cta {
  border-radius: 3px;
  border-color: var(--color-brand);
  background: var(--color-brand);
  color: var(--color-text-on-primary);
}

:root[data-style='retro'] .login-cta:hover {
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
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast), color var(--transition-fast),
    border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.icon-nav-btn:hover {
  background: var(--color-surface-subtle);
  color: var(--color-text);
}

.icon-nav-btn.is-active {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  border-color: var(--color-brand-border);
}

:root[data-style='retro'] .icon-nav-btn {
  background: var(--color-surface);
  border: 1px solid var(--color-border-paper);
  box-shadow: none;
}

:root[data-style='retro'] .icon-nav-btn:hover {
  background: var(--color-surface-hover);
  color: var(--color-brand);
}

:root[data-style='retro'] .icon-nav-btn.is-active {
  background: var(--color-brand-soft);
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
  color: #fff;
  border-radius: var(--radius-pill);
  border: 1.5px solid #fff;
}

:root[data-style='retro'] .icon-nav-btn__badge {
  border-radius: var(--radius-sm);
  border: 1px solid var(--color-border-ink);
}

.account-trigger {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 32px;
  padding: 0 10px 0 5px;
  background: var(--color-surface);
  color: var(--color-text);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: background-color var(--transition-fast), border-color var(--transition-fast);
}

.account-trigger:hover {
  background: var(--color-surface-hover);
  border-color: var(--color-border-ink);
}

:root[data-style='retro'] .account-trigger {
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border-paper);
  box-shadow: none;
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
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  color: var(--color-text);
}

:root[data-style='retro'] .mobile-menu-btn {
  border: 1.5px solid var(--color-border-ink);
  box-shadow: var(--shadow-xs);
}

.mobile-nav-panel {
  display: none;
  border-top: 1px solid var(--color-border-soft);
  background: var(--color-surface);
  padding: 10px 16px 14px;
}

.mobile-nav-links {
  display: grid;
  gap: 4px;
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

.mobile-style-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 8px;
  padding: 10px 12px 2px;
  border-top: 1px solid var(--color-border-soft);
}

.mobile-style-row__label {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

@media (max-width: 1120px) {
  .account-trigger__name, .account-trigger__caret, .header-style-switcher { display: none; }
  .account-trigger { padding: 4px; }
  .mobile-menu-btn { display: inline-flex; }
  .mobile-nav-panel { display: block; }
}
@media (max-width: 900px) {
  .main-nav, .publish-cta { display: none; }
}
@media (max-width: 540px) {
  .site-header__inner {
    grid-template-columns: minmax(0, 1fr) auto;
    row-gap: 6px;
    padding-block: 9px;
  }
  .site-header__search { grid-row: 2; grid-column: 1 / -1; max-width: none; }
  .site-header__right { grid-row: 1; grid-column: 2; gap: 6px; }
}
@media (max-width: 345px) {
  .site-brand__text { display: none; }
}
</style>
