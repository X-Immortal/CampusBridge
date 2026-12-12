<script setup lang="ts">
import BrandLogo from '@/components/shared/BrandLogo.vue'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ChevronDown,
  ClipboardList,
  LogOut,
  Settings,
  PenLine,
  Plus,
  ShieldCheck,
  UserRound
} from '@lucide/vue'
import { useSessionStore } from '@/stores/session'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useInboxStore } from '@/stores/inbox'
import { useChatConnection } from '@/stores/chat-connection'
import { useNotificationStore } from '@/stores/notification'
import { useAction } from '@/composables/useRequest'
import GlobalSearch from '@/components/shared/GlobalSearch.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const inbox = useInboxStore()
const notifications = useNotificationStore()
const overview = useTaskOverviewStore()
watch(() => session.identity?.id, () => {
  overview.pending = undefined
  void overview.refresh()
}, { immediate: true })

watch(() => notifications.revision, (_, __, onCleanup) => {
  const timer = setTimeout(overview.refresh, 200)
  onCleanup(() => clearTimeout(timer))
})

// 招募到期时没有新消息，重新回到页面时也要核对待办。
function refreshVisibleTasks() {
  if (document.visibilityState === 'visible' && session.identity) void overview.refresh()
}
onMounted(() => {
  document.addEventListener('visibilitychange', refreshVisibleTasks)
})
const timer = window.setInterval(refreshVisibleTasks, 60_000)
onUnmounted(() => {
  window.clearInterval(timer)
  document.removeEventListener('visibilitychange', refreshVisibleTasks)
})

const chat = useChatConnection()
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

const { busy, run } = useAction()

const primaryLinks = computed(() => [
  { name: 'home', label: '发现', count: 0 },
  ...(session.identity ? [
    { name: 'my-tasks', label: '我的任务', count: overview.pending },
    { name: 'messages', label: '消息', count: inbox.messages + inbox.notifications }
  ] : [])
])

const displayName = computed(() => {
  if (!session.identity) return ''
  return inbox.profile?.nickname?.trim() || (session.isAdmin ? '管理员' : '我的账户')
})

const mineRoutes = ['my-tasks', 'task-publish', 'task-repost', 'task-draft-edit', 'fulfillment-detail', 'dispute-detail']

function isPrimaryActive(name: string) {
  const current = String(route.name ?? '')
  if (current === 'task-detail') {
    const back = router.options.history.state.back
    const from = typeof back === 'string' ? router.resolve(back).name : undefined
    if (from === 'my-tasks' || from === 'fulfillment-detail') return name === 'my-tasks'
  }
  if (name === 'home') return ['home', 'post-detail', 'task-detail'].includes(current)
  if (name === 'messages') return ['messages', 'message-thread', 'message-notifications'].includes(current)
  return mineRoutes.includes(current)
}

async function logout() {
  if (await run(session.logout, '已退出登录')) {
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
                <span v-if="item.count" class="main-nav__badge tabular">
                  {{ item.count > 99 ? '99+' : item.count }}
                </span>
              </router-link>
            </template>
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
                  <el-dropdown-item command="account">
                    <Settings :size="14" class="menu-icon" aria-hidden="true" />
                    个人中心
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

.main-nav__badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 17px;
  height: 17px;
  margin-left: 5px;
  padding: 0 5px;
  vertical-align: 1px;
  font-size: 0.68rem;
  font-weight: 700;
  color: var(--color-text-on-primary);
  background: var(--color-brand);
  border-radius: var(--radius-badge);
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

@media (max-width: 1120px) {
  .account-trigger__name { display: none; }
  .account-trigger { padding: 4px; }
  .site-brand { --brand-wordmark-display: none; }
}

@media (max-width: 900px) {
  .site-header__inner {
    grid-template-columns: auto minmax(0, 1fr) auto;
    gap: 5px 12px;
    padding: 9px 0 5px;
  }
  .site-header__left { display: contents; }
  .site-header__search { max-width: none; }
  .main-nav {
    grid-column: 1 / -1;
    grid-row: 2;
    justify-content: center;
  }
  .main-nav__link {
    text-align: center;
    min-width: 24%;
  }
  .site-header__right { gap: 6px; }
}

@media (max-width: 540px) {
  .site-header__inner { column-gap: 6px; }
  .publish-cta { padding-inline: 8px; }
  .publish-cta__caret { display: none; }
  .main-nav__link { flex: 1 0 auto; padding: 8px 3px; }
}
</style>
