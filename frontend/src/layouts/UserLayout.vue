<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Bell,
  ChevronDown,
  Coins,
  Flag,
  LayoutGrid,
  LogOut,
  MessageSquare,
  Plus,
  Settings,
  ShieldCheck,
  User
} from '@lucide/vue'
import { useSessionStore } from '@/stores/session'
import { useInboxStore } from '@/stores/inbox'
import { useChatConnection } from '@/stores/chat-connection'
import { useNotificationStore } from '@/stores/notification'
import { useAction } from '@/composables/useRequest'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const inbox = useInboxStore()
const notifications = useNotificationStore()
const chat = useChatConnection()

watch(() => session.identity ? session.sessionVersion : undefined, (version, _, onCleanup) => {
  if (version === undefined) return
  notifications.connect()
  chat.connect()
  onCleanup(() => {
    notifications.stop()
    chat.stop()
  })
}, { immediate: true })

const { busy, run } = useAction()

const primaryLinks = [
  { name: 'home', label: '发现' },
  { name: 'tasks', label: '任务大厅' },
  { name: 'posts', label: '校园社区' }
] as const

const accountLabel = computed(() => {
  if (!session.identity) return ''
  return session.isAdmin ? '管理员' : '我的账户'
})

const workspaceActive = computed(() => {
  const name = String(route.name ?? '')
  return ['my-tasks', 'task-drafts', 'task-applications', 'my-fulfillments'].includes(name)
})

function isPrimaryActive(name: string) {
  if (name === 'home') return route.name === 'home'
  if (name === 'tasks') return ['tasks', 'task-detail', 'task-publish'].includes(String(route.name ?? ''))
  if (name === 'posts') return ['posts', 'post-detail'].includes(String(route.name ?? ''))
  return route.name === name
}

async function logout() {
  if (await run(session.logout, '已退出登录')) await router.push('/')
}

function handleAccountCommand(command: string) {
  if (command === 'logout') {
    void logout()
    return
  }
  if (router.hasRoute(command)) {
    void router.push({ name: command })
  }
}
</script>

<template>
  <div class="user-shell">
    <header class="paper-header">
      <div class="paper-header__inner">
        <div class="paper-header__left">
          <router-link class="paper-brand" to="/">
            <span class="paper-brand__stamp mono" aria-hidden="true">CB</span>
            <span class="paper-brand__copy">
              <span class="paper-brand__name">CampusBridge</span>
              <span class="paper-brand__tag mono">CAMPUS AID</span>
            </span>
          </router-link>

          <nav class="folder-nav" aria-label="主导航">
            <template v-for="item in primaryLinks" :key="item.name">
              <router-link
                v-if="router.hasRoute(item.name)"
                :to="{ name: item.name }"
                class="folder-tab"
                :class="{ 'is-active': isPrimaryActive(item.name) }"
              >
                {{ item.label }}
              </router-link>
            </template>
            <router-link
              v-if="session.identity && router.hasRoute('my-tasks')"
              :to="{ name: 'my-tasks' }"
              class="folder-tab"
              :class="{ 'is-active': workspaceActive }"
            >
              工作台
            </router-link>
          </nav>
        </div>

        <nav class="paper-header__right" aria-label="个人导航">
          <template v-if="session.identity">
            <router-link v-if="router.hasRoute('task-publish')" :to="{ name: 'task-publish' }">
              <el-button type="primary" size="small">
                <Plus :size="14" class="btn-icon" aria-hidden="true" />
                发布任务
              </el-button>
            </router-link>

            <router-link
              v-if="router.hasRoute('conversations')"
              :to="{ name: 'conversations' }"
              class="icon-nav-btn"
              :class="{ 'is-active': String(route.name ?? '').startsWith('conversation') }"
              aria-label="私聊"
              title="私聊"
            >
              <MessageSquare :size="16" aria-hidden="true" />
              <span v-if="inbox.messages" class="icon-nav-btn__badge mono">{{ inbox.messages > 99 ? '99+' : inbox.messages }}</span>
            </router-link>

            <router-link
              v-if="router.hasRoute('notifications')"
              :to="{ name: 'notifications' }"
              class="icon-nav-btn"
              :class="{ 'is-active': route.name === 'notifications' }"
              aria-label="通知"
              title="通知"
            >
              <Bell :size="16" aria-hidden="true" />
              <span v-if="inbox.notifications" class="icon-nav-btn__badge mono">{{ inbox.notifications > 99 ? '99+' : inbox.notifications }}</span>
            </router-link>

            <el-dropdown trigger="click" @command="handleAccountCommand">
              <button type="button" class="account-pill" :disabled="busy" aria-label="个人菜单">
                <span class="account-pill__avatar" aria-hidden="true"><User :size="13" /></span>
                <span class="account-pill__name">{{ accountLabel }}</span>
                <ChevronDown :size="14" aria-hidden="true" />
              </button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-if="router.hasRoute('my-tasks')" command="my-tasks">
                    <LayoutGrid :size="14" class="menu-icon" aria-hidden="true" />
                    任务工作台
                  </el-dropdown-item>
                  <el-dropdown-item v-if="router.hasRoute('points')" command="points">
                    <Coins :size="14" class="menu-icon" aria-hidden="true" />
                    积分明细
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
            <router-link v-if="router.hasRoute('register')" :to="{ name: 'register', query: { redirect: route.fullPath } }">
              <el-button size="small">注册</el-button>
            </router-link>
            <router-link :to="{ name: 'login', query: { redirect: route.fullPath } }">
              <el-button type="primary" size="small">登录</el-button>
            </router-link>
          </template>
        </nav>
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

.paper-header {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--color-shell);
  border-bottom: 1.5px solid var(--color-border-ink);
}

.paper-header__inner {
  width: min(100%, var(--layout-max));
  margin-inline: auto;
  padding: 10px clamp(16px, 3.5vw, 28px) 0;
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10px 20px;
}

.paper-header__left {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 8px 24px;
}

.paper-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding-bottom: 10px;
}

.paper-brand__stamp {
  width: 30px;
  height: 30px;
  display: inline-flex;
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

.paper-brand__copy {
  display: grid;
  line-height: 1.1;
}

.paper-brand__name {
  font-size: 1rem;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--color-text);
}

.paper-brand__tag {
  font-size: 0.65rem;
  color: var(--color-text-muted);
  letter-spacing: 0.06em;
  margin-top: 2px;
}

.folder-nav {
  display: flex;
  align-items: flex-end;
  gap: 4px;
}

.folder-tab {
  position: relative;
  padding: 8px 15px 9px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  border: 1.5px solid transparent;
  border-bottom: none;
  border-radius: 3px 3px 0 0;
  transition: color var(--transition-fast), background-color var(--transition-fast);
}

.folder-tab:hover {
  color: var(--color-text);
  background: rgba(251, 249, 242, 0.55);
}

.folder-tab.is-active {
  background: var(--color-bg);
  color: var(--color-brand);
  font-weight: 700;
  border-color: var(--color-border-ink);
  margin-bottom: -1.5px;
  padding-bottom: 10.5px;
}

.paper-header__right {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding-bottom: 8px;
}

.btn-icon {
  margin-right: 4px;
}

.icon-nav-btn {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 34px;
  height: 32px;
  padding: 0 8px;
  gap: 5px;
  background: var(--color-surface);
  color: var(--color-text-secondary);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-control);
  box-shadow: var(--shadow-sm);
  transition: background-color var(--transition-fast), color var(--transition-fast), transform var(--transition-fast);
}

.icon-nav-btn:hover {
  background: var(--color-surface-hover);
  color: var(--color-text);
}

.icon-nav-btn.is-active {
  background: var(--color-brand-soft);
  color: var(--color-brand);
}

.icon-nav-btn__badge {
  padding: 0 5px;
  line-height: 16px;
  font-size: 0.7rem;
  font-weight: 700;
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  border-radius: var(--radius-sm);
}

.account-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 32px;
  padding: 0 10px 0 5px;
  background: var(--color-surface);
  color: var(--color-text);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-control);
  box-shadow: var(--shadow-sm);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: background-color var(--transition-fast), transform var(--transition-fast);
}

.account-pill:hover {
  background: var(--color-surface-hover);
}

.account-pill__avatar {
  width: 22px;
  height: 22px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: var(--color-brand-soft);
  color: var(--color-brand);
  border: 1px solid var(--color-brand-border);
  border-radius: var(--radius-sm);
  font-size: 0.72rem;
  font-weight: 700;
}

.account-pill__name {
  max-width: 96px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.menu-icon {
  margin-right: 8px;
  color: var(--color-text-secondary);
}

@media (max-width: 720px) {
  .paper-header__inner {
    padding-top: 8px;
  }
  .account-pill__name {
    display: none;
  }
  .folder-tab {
    padding: 7px 11px 8px;
  }
}
</style>
