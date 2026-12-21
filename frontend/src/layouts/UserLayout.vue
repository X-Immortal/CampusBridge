<script setup lang="ts">
import { connectTabChanges, onTabChange } from '@/composables/tabChanges'
import BrandLogo from '@/components/shared/BrandLogo.vue'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ChevronDown,
  ClipboardList,
  FileEdit,
  PenLine,
  Plus
} from '@lucide/vue'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import { useSessionStore } from '@/stores/session'
import { useTaskOverviewStore } from '@/stores/task-overview'
import { useInboxStore } from '@/stores/inbox'
import { useChatConnection } from '@/stores/chat-connection'
import { useNotificationStore } from '@/stores/notification'
import PersonalCard from '@/components/account/PersonalCard.vue'
import GlobalSearch from '@/components/shared/GlobalSearch.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const search = useDiscoverySearch()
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
onTabChange(change => {
  if (change.kind === 'task') refreshVisibleTasks()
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
  if (version === undefined || !session.identity) return
  const disconnect = connectTabChanges(session.identity.id, version)
  notifications.connect()
  chat.connect()
  onCleanup(() => {
    disconnect?.()
    notifications.stop()
    chat.stop()
  })
}, { immediate: true })


const primaryLinks = computed(() => [
  { name: 'home', label: '发现', count: 0 },
  ...(session.identity ? [
    { name: 'my-tasks', label: '我的任务', count: overview.pending },
    { name: 'messages', label: '消息', count: inbox.messages + inbox.notifications }
  ] : [])
])

const messageRoutes = ['messages', 'message-thread', 'message-notifications']
const collaborationRoutes = ['dispute-detail', 'task-candidates', 'task-review', 'task-edit']
const mineRoutes = ['my-tasks', 'task-publish', 'task-repost', 'task-draft-edit', ...collaborationRoutes]
const taskDetail = computed(() => route.name === 'task-detail' || route.name === 'task-candidates')
const taskEditor = computed(() => ['task-publish', 'task-edit', 'task-repost', 'task-draft-edit'].includes(String(route.name)))
const postEditor = computed(() => route.name === 'post-publish' || route.name === 'post-edit')
// 只在第一次展开时记录居中留白，后续内容从原位置向下延伸。
const paperGap = ref<string>()
function anchorPaper(event: MouseEvent) {
  if (paperGap.value || !(taskDetail.value || taskEditor.value || postEditor.value)) return
  if (!(event.target instanceof Element) || !event.target.closest('summary, button[aria-expanded]')) return
  if (!window.matchMedia('(min-width: 881px)').matches) return
  const main = event.currentTarget as HTMLElement
  const top = main.getBoundingClientRect().top + window.scrollY
  const gap = top - (headerElement.value?.offsetHeight ?? 0) - parseFloat(getComputedStyle(main).marginTop)
  paperGap.value = '0 0 ' + Math.max(0, gap) + 'px'
}
function resetPaper() { paperGap.value = undefined }
watch(() => route.path, resetPaper)
onMounted(() => window.addEventListener('resize', resetPaper))
onUnmounted(() => window.removeEventListener('resize', resetPaper))

const taskPage = computed(() => !taskEditor.value && !taskDetail.value && ['my-tasks', ...collaborationRoutes].includes(String(route.name)))

// 新标签页没有站内后退记录，只从同站来源判断所属栏目。
const referrer = document.referrer.startsWith(location.origin + '/') ? new URL(document.referrer).pathname : undefined

function isPrimaryActive(name: string) {
  const current = String(route.name ?? '')
  if (['task-detail', 'post-detail', ...collaborationRoutes].includes(current)) {
    const back = router.options.history.state.back
    const source = typeof back === 'string' ? back : referrer
    const from = source ? String(router.resolve(source).name) : ''
    if (from.startsWith('message')) return name === 'messages'
    if (mineRoutes.includes(from)) return name === 'my-tasks'
    if (['user-profile', 'reports', 'points', 'account'].includes(from)) return false
  }
  if (name === 'home') return !search.keyword && ['home', 'post-detail', 'task-detail'].includes(current)
  if (name === 'messages') return current === 'report-decision' || messageRoutes.includes(current)
  return mineRoutes.includes(current)
}

function handlePublish(command: string) {
  if (command === 'drafts') void router.push({ name: 'my-tasks', query: { board: 'drafts' } })
  if (command === 'task' && router.hasRoute('task-publish')) void router.push({ name: 'task-publish' })
  if (command === 'post' && router.hasRoute('post-publish')) void router.push({ name: 'post-publish' })
}

</script>

<template>
  <div class="user-shell" :style="{ '--paper-gap': paperGap }" :class="{
    'user-shell--tasks': taskPage,
    'user-shell--editor': taskEditor || postEditor,
    'user-shell--post-editor': postEditor,
    'user-shell--search': !!search.keyword,
    'user-shell--profile': route.name === 'user-profile',
    'user-shell--post': route.name === 'post-detail',
    'user-shell--detail': taskDetail,
    'user-shell--desk': route.name === 'my-tasks',
    'user-shell--messages': messageRoutes.includes(String(route.name)),
    'user-shell--thread': route.name === 'message-thread'
  }">
    <header ref="headerElement" class="site-header">
      <div class="site-header__inner">
        <div class="site-header__left" :class="{ 'site-header__left--member': session.identity }">
          <router-link class="site-brand" to="/" aria-label="CampusBridge">
            <BrandLogo />
          </router-link>

          <nav class="main-nav" aria-label="主导航">
            <template v-for="item in primaryLinks" :key="item.name">
              <router-link
                v-if="router.hasRoute(item.name)"
                :to="item.name === 'home' && search.keyword ? search.returnTarget : { name: item.name }"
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
                  发布帖子
                </el-dropdown-item>
                <el-dropdown-item v-if="session.identity?.verified" command="drafts" divided>
                  <FileEdit :size="14" class="menu-icon" aria-hidden="true" />
                  继续写任务草稿
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <PersonalCard v-if="session.identity" :key="session.sessionVersion" />
          <template v-else-if="router.hasRoute('login') && route.name !== 'login'">
            <router-link class="login-cta" :to="{ name: 'login', query: { redirect: route.fullPath } }">登录</router-link>
          </template>

        </nav>
      </div>
    </header>

    <main class="app-main" @click.capture="anchorPaper" :class="{ 'task-main--list': route.name === 'my-tasks' }">
      <router-view :key="session.sessionVersion" />
    </main>
  </div>
</template>

<style scoped>
.user-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.user-shell--tasks {
  min-height: 100dvh;
}
:is(.user-shell--search, .user-shell--profile) .app-main {
  flex: 1;
  width: min(calc(100% - 32px), 820px);
  margin: 16px auto;
  padding: 0;
  border-radius: 14px;
}
.user-shell--search .app-main { display: grid; }
.user-shell--profile .app-main {
  display: flex;
  flex-direction: column;
  width: min(calc(100% - 32px), 856px);
}
.user-shell--post .app-main { max-width: 1120px; }
@media (min-width: 901px) and (max-width: 1180px) {
  .user-shell--post .app-main { max-width: 820px; }
}
@media (max-width: 700px) {
  :is(.user-shell--search, .user-shell--profile) .app-main { width: 100%; margin: 8px 0 0; border-radius: 0; }
}
.user-shell--tasks .app-main {
  --task-gutter: 28px;
  flex: none;
  width: min(calc(100% - 32px), 1120px);
  margin: 16px auto;
  padding: 0;
  border: 0;
  border-radius: 14px;
  overflow: clip;
  background: var(--color-surface);
  box-shadow: 0 6px 24px rgb(32 46 81 / 7%);
}
.user-shell--tasks .app-main:not(.task-main--list) { max-width: 920px; }
.user-shell--tasks .task-main--list { display: flex; flex-direction: column; }
.user-shell--detail .app-main { flex: none; }
.user-shell--editor .app-main {
  --editor-pad: clamp(16px, 3vw, 36px);
  flex: none;
  width: min(1080px, 100% - 32px);
  margin: 16px auto;
  padding: 0;
}
.user-shell--post-editor .app-main { max-width: 860px; }
@media (max-width: 900px) {
  .user-shell--editor .app-main { width: 100%; margin: 10px auto 0; }
}
@media (min-width: 881px) {
  .user-shell--detail .app-main {
    width: min(888px, 100% - 32px);
    padding: 20px 40px 32px;
    margin: 16px auto;
  }
  .user-shell--desk .task-main--list {
    height: min(816px, max(360px, 100dvh - var(--header-offset, 60px) - 32px));
  }
  :is(.user-shell--detail, .user-shell--desk, .user-shell--editor) { min-height: 100dvh; }
  :is(.user-shell--detail, .user-shell--desk, .user-shell--editor) .site-header { order: -1; }
  :is(.user-shell--detail, .user-shell--desk, .user-shell--editor)::before,
  :is(.user-shell--detail, .user-shell--desk, .user-shell--editor)::after {
    content: '';
    flex: 1 0 0px;
  }
  :is(.user-shell--detail, .user-shell--desk, .user-shell--editor)::before { flex: var(--paper-gap, .81 0 0px); }
}
@media (max-width: 880px) {
  .user-shell--tasks .app-main { --task-gutter: 16px; margin-block: 10px; }
  .user-shell--desk .task-main--list { min-height: calc(100dvh - var(--header-offset, 60px) - 20px); }
  .user-shell--detail .app-main { min-height: calc(100dvh - var(--header-offset, 60px) - 10px); }
}
@media (max-width: 720px) {
  .user-shell--tasks .app-main { width: calc(100% - 16px); }
}

.user-shell--messages {
  height: 100dvh;
  min-height: 0;
}
.user-shell--messages .site-header { flex: none; }
.user-shell--messages .app-main {
  width: min(1244px, 100% - 56px);
  margin: 16px auto;
  padding: 0;
  min-height: 0;
  border: 0;
  border-radius: 14px;
  overflow: hidden;
}
@media (max-width: 900px) {
  .user-shell--messages .app-main { width: 100%; margin: 0; border-radius: 0; }
}
@media (max-width: 780px) {
  .user-shell--thread .site-header { display: none; }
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
  --header-gutter: clamp(16px, 3vw, 28px);
  --group-gap: clamp(16px, 8vw - 56px, 52px);
  width: min(100% - 32px, var(--layout-max));
  min-height: var(--header-height);
  margin-inline: auto;
  padding: 0 var(--header-gutter);
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  column-gap: var(--group-gap);
}

.site-header__search {
  justify-self: center;
  max-width: 512px;
}

.site-header__left {
  display: flex;
  align-items: center;
  gap: var(--group-gap);
}

.site-brand {
  display: inline-flex;
  align-items: center;
}

.main-nav {
  display: flex;
  align-items: center;
  gap: clamp(4px, 2vw - 16px, 10px);
}

.main-nav__link {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 36px;
  padding-inline: clamp(8px, 1vw, 14px);
  white-space: nowrap;
  font-size: var(--font-size-base);
  font-weight: 500;
  color: var(--color-text-secondary);
  border-radius: var(--radius-control);
  transition: color var(--transition-fast), background-color var(--transition-fast);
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
  font-size: 0.68rem;
  font-weight: 700;
  color: var(--color-text-on-primary);
  background: var(--color-brand);
  border-radius: var(--radius-badge);
}

.publish-cta {
  height: 36px;
  padding: 0 14px;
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
  height: 36px;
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
  gap: 24px;
}

.menu-icon {
  margin-right: 8px;
  color: var(--color-text-muted);
}

@media (max-width: 900px) {
  .site-header__inner {
    --group-gap: 14px;
    row-gap: 6px;
    padding: 8px 0;
  }
  .site-header__left--member { display: contents; }
  .site-header__search { max-width: none; }
  .site-header__left--member .main-nav {
    grid-column: 1 / -1;
    grid-row: 2;
    justify-self: center;
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    width: min(100%, 520px);
  }
  .main-nav__link { padding-inline: 6px; }
  .site-header__right { gap: 16px; }
}

@media (max-width: 640px) {
  .site-brand { --brand-wordmark-display: none; }
  .site-header__inner { --group-gap: 8px; width: calc(100% - 24px); }
  .site-header__right { gap: 12px; }
  .publish-cta, .login-cta { padding-inline: 8px; }
  .publish-cta__caret { display: none; }
}

@media (max-width: 420px) {
  .site-header__inner { --group-gap: 6px; }
  .main-nav__link { font-size: var(--font-size-sm); }
  .publish-cta svg { display: none; }
}

.user-shell .app-main:has(> .unavailable, > .verification-gate) {
  flex: none;
  width: min(calc(100% - 32px), 460px);
  min-height: 0;
  padding: 0;
  margin-block: auto;
  border-radius: var(--sheet-radius);
}
@media (max-height: 520px) {
  .user-shell .app-main:has(> .unavailable, > .verification-gate) { margin-block: 16px; }
}
</style>
