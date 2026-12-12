<script setup lang="ts">
import { computed, nextTick, onScopeDispose, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import type { RouteLocationRaw } from 'vue-router'
import {
  ArrowRight, BadgeCheck, Bell, CheckCheck, ClipboardList, MapPin,
  MessageSquare, MessageSquarePlus, Search, ShieldAlert, ShieldBan, UserRound
} from '@lucide/vue'
import { searchUsers } from '@/api/account'
import { createConversation, listConversations, markAllConversationsRead } from '@/api/chat'
import { deleteNotification, listNotifications, markAllNotificationsRead, markNotificationRead } from '@/api/notification'
import type { Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { useChatConnection } from '@/stores/chat-connection'
import { useInboxStore } from '@/stores/inbox'
import { useNotificationStore } from '@/stores/notification'
import { useSessionStore } from '@/stores/session'
import BlockListDrawer from '@/components/chat/BlockListDrawer.vue'
import ChatThread from '@/components/chat/ChatThread.vue'
import EmptyState from '@/components/shared/EmptyState.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

type Notification = Schema<'NotificationView'>
type NotificationType = NonNullable<Notification['type']>
type Channel = 'messages' | 'notifications'
type Category = 'task' | 'social' | 'system'
const channels: { key: Channel; label: string; icon: typeof MessageSquare }[] = [
  { key: 'messages', label: '私信', icon: MessageSquare },
  { key: 'notifications', label: '通知', icon: Bell }
]
const categories = { all: '全部', task: '任务', social: '互动', system: '系统' }
const channelTypes: Record<Category, NotificationType[]> = {
  task: [
    'DIRECT_ACCEPTED', 'APPLICATION_CREATED', 'APPLICATION_ACCEPTED', 'APPLICATION_REJECTED',
    'PROOF_SUBMITTED', 'COMPLETION_CONFIRMED', 'COMPLETION_REJECTED',
    'CONFIRMATION_TIMEOUT_REMINDER', 'CONFIRMATION_TIMEOUT_COMPLETED',
    'OPEN_TIMEOUT_REMINDER', 'OPEN_TIMEOUT_CANCELLED',
    'PROVIDER_WITHDRAWN', 'FULFILLMENT_COMPLETED', 'DISPUTE_OPENED', 'DISPUTE_RESOLVED', 'REVIEW_RECEIVED'
  ],
  social: ['POST_REPLY', 'REPLY_PINNED', 'USER_FOLLOWED'],
  system: ['CONTENT_REVIEWED', 'REPORT_RESOLVED', 'VERIFICATION_REVIEWED', 'ACCOUNT_DISABLED', 'ACCOUNT_ENABLED', 'WELCOME']
}

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const inbox = useInboxStore()
const socket = useChatConnection()
const notifications = useNotificationStore()

const conversationId = computed(() => Number(route.params.conversationId) || 0)
const channel = computed<Channel>(() => route.name === 'message-notifications' ? 'notifications' : 'messages')
const category = computed(() => {
  const kind = route.query.kind
  return kind === 'task' || kind === 'social' || kind === 'system' ? kind : 'all'
})
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q.trim() : '')
const unread = computed(() => route.query.unread === '1')
const filtered = computed(() => !!keyword.value || unread.value || category.value !== 'all')
const search = ref('')
watch(keyword, value => { search.value = value }, { immediate: true })
const noticeScroll = ref<HTMLElement>()
let restoreTop = Number(router.options.history.state.noticeTop) || 0
onBeforeRouteLeave(() => {
  if (noticeScroll.value) {
    window.history.replaceState({ ...window.history.state, noticeTop: noticeScroll.value.scrollTop }, '')
  }
})

function filterNotices(kind = category.value, unreadOnly = unread.value, q = search.value.trim()) {
  void router.replace({ name: 'message-notifications', query: {
    kind: kind === 'all' ? undefined : kind, unread: unreadOnly ? '1' : undefined, q: q || undefined
  } })
}

const page = ref(1)
const channelPage = computed({
  get: () => Math.max(1, Math.floor(Number(route.query.page) || 1)),
  set: value => { void router.replace({ query: { ...route.query, page: value > 1 ? value : undefined } }) }
})

const blockDrawer = ref(false)
const blockRevision = ref(0)
const searchKeyword = ref('')

const conversations = useRequest<Awaited<ReturnType<typeof listConversations>>>()
const userSearch = useRequest<Schema<'PagedResultUserSearchView'>>()
const noticeFeed = useRequest<Awaited<ReturnType<typeof listNotifications>>>()
const { busy, run } = useAction()
let refreshTimer: ReturnType<typeof setTimeout> | undefined
let searchTimer: ReturnType<typeof setTimeout> | undefined

const trimmedSearch = computed(() => searchKeyword.value.trim())
const isSearching = computed(() => trimmedSearch.value.length > 0)
const searchCandidates = computed(() =>
  (userSearch.data.value?.items ?? []).filter(user => user.userId && user.userId !== session.identity?.id)
)

const refreshConversations = () => conversations.load(() => listConversations({ page: page.value }))

function synchronize() {
  clearTimeout(refreshTimer)
  refreshTimer = setTimeout(() => void refreshConversations(), 100)
}

async function reloadChannel() {
  await noticeFeed.load(() => listNotifications({
    types: category.value === 'all' ? undefined : channelTypes[category.value],
    keyword: keyword.value || undefined,
    unreadOnly: unread.value || undefined,
    page: channelPage.value, size: 20
  }))
  if (restoreTop && !noticeFeed.loading.value && !noticeFeed.error.value) {
    await nextTick()
    noticeScroll.value?.scrollTo(0, restoreTop)
    restoreTop = 0
  }
  if (channel.value === 'notifications' && !noticeFeed.error.value && !noticeFeed.loading.value
    && channelPage.value > 1 && !channelNotices.value.length) {
    channelPage.value = Math.max(1, Math.ceil((noticeFeed.data.value?.total ?? 0) / 20))
  }
}

const channelNotices = computed(() => noticeFeed.data.value?.items ?? [])

async function runUserSearch() {
  const q = trimmedSearch.value
  if (!q) {
    userSearch.data.value = undefined
    userSearch.error.value = ''
    return
  }
  await userSearch.load(() => searchUsers({ keyword: q, page: 1, size: 20 }))
}

watch([page, () => session.sessionVersion], refreshConversations, { immediate: true })
watch([channelPage, channel, category, keyword, unread], () => {
  noticeScroll.value?.scrollTo(0, 0)
  if (channel.value !== 'messages') void reloadChannel()
}, { immediate: true })
watch(() => socket.synchronization, synchronize)
watch(() => socket.latest, frame => {
  if (frame?.type === 'MESSAGE') synchronize()
})
watch(() => notifications.revision, () => {
  if (channel.value !== 'messages') void reloadChannel()
})
watch(searchKeyword, () => {
  clearTimeout(searchTimer)
  if (!trimmedSearch.value) {
    userSearch.data.value = undefined
    userSearch.error.value = ''
    return
  }
  searchTimer = setTimeout(() => void runUserSearch(), 220)
})
onScopeDispose(() => {
  clearTimeout(refreshTimer)
  clearTimeout(searchTimer)
})

function selectChannel(next: Channel) {
  void router.replace(next === 'messages' ? { name: 'messages', query: { tab: 'private' } } : { name: 'message-notifications' })
}

async function startChat(user: Schema<'UserSearchView'>) {
  if (!user.userId) return
  let createdId: number | undefined
  const ok = await run(async () => {
    const conversation = await createConversation({ peerUserId: user.userId! })
    createdId = conversation.id
  })
  if (ok && createdId) {
    searchKeyword.value = ''
    synchronize()
    await router.push({ name: 'message-thread', params: { conversationId: createdId } })
  }
}

async function readConversations() {
  await run(async () => {
    await markAllConversationsRead()
    await Promise.all([refreshConversations(), inbox.refreshMessages()])
  }, '全部私信已标为已读')
}

async function readNotices() {
  await run(async () => {
    await markAllNotificationsRead()
    await Promise.all([reloadChannel(), inbox.refreshNotifications()])
  }, '全部通知已标为已读')
}

async function readNotice(notice: Notification, open = false) {
  const target = open && destination(notice)
  if (!notice.id) return
  if (!notice.readAt) {
    const ok = await run(async () => {
      await markNotificationRead(notice.id!)
      await Promise.allSettled([inbox.refreshNotifications(), reloadChannel()])
    })
    if (!ok) return
  }
  if (target) await router.push(target)
}

async function removeNotice(id: number) {
  await run(async () => {
    await deleteNotification(id)
    await Promise.allSettled([inbox.refreshNotifications(), reloadChannel()])
  }, '通知已删除')
}

function actionLabel(type?: Notification['relatedType']) {
  const labels = {
    USER: '查看主页', VERIFICATION: '查看审核结果', POST: '查看讨论', TASK: '查看任务',
    FULFILLMENT: '查看任务进展', DISPUTE: '查看争议进展', REPORT: '查看处理结果',
    REVIEW: '查看评价', CONTENT_REVIEW: '查看审核结果'
  }
  return type ? labels[type] : '查看详情'
}

function destination(notice: Notification): RouteLocationRaw | undefined {
  const id = notice.relatedId
  const type = notice.relatedType
  if (!id || !type || type === 'REVIEW' || type === 'CONTENT_REVIEW') return undefined
  const targets = {
    USER: { name: 'user-profile', params: { userId: id } },
    VERIFICATION: { name: 'account', query: { section: 'verification' } },
    POST: { name: 'post-detail', params: { postId: id }, hash: notice.type === 'CONTENT_REVIEWED' ? '' : '#post-replies' },
    TASK: { name: 'task-detail', params: { taskId: id } },
    FULFILLMENT: { name: 'fulfillment-detail', params: { fulfillmentId: id } },
    DISPUTE: { name: 'dispute-detail', params: { disputeId: id } },
    REPORT: { name: 'report-decision', params: { reportId: id } }
  } as const
  const target = targets[type]
  return router.hasRoute(target.name) ? target : undefined
}

/** 通知按日期分段，只用在归档段；待处理段不带日期，因为它本来就是「还没过去的事」。 */
const noticeDays = computed(() => {
  const groups: { key: string; label: string; items: Notification[] }[] = []
  for (const notice of channelNotices.value) {
    const created = notice.createdAt ? new Date(notice.createdAt) : undefined
    const key = created && !Number.isNaN(created.getTime()) ? created.toDateString() : 'unknown'
    const last = groups.at(-1)
    if (last?.key === key) last.items.push(notice)
    else groups.push({ key, label: dayLabel(created), items: [notice] })
  }
  return groups
})

function dayLabel(date?: Date) {
  if (!date || Number.isNaN(date.getTime())) return '更早'
  const today = new Date()
  const startOfToday = new Date(today.getFullYear(), today.getMonth(), today.getDate()).getTime()
  const startOfDay = new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime()
  const diff = Math.round((startOfToday - startOfDay) / 86_400_000)
  if (diff <= 0) return '今天'
  if (diff === 1) return '昨天'
  return `${date.getMonth() + 1} 月 ${date.getDate()} 日`
}

function noticeIcon(notice: Notification) {
  if (notice.type === 'USER_FOLLOWED') return UserRound
  if (notice.type === 'POST_REPLY' || notice.type === 'REPLY_PINNED') return MessageSquare
  if (notice.type && channelTypes.task.includes(notice.type)) return ClipboardList
  return ShieldAlert
}

const channelLabel = computed(() => channels.find(item => item.key === channel.value)?.label ?? '消息')
</script>

<template>
  <section class="page-detail messages-page">
    <div v-if="socket.state === 'disconnected'" class="status-banner status-banner--warning messages-banner">
      <span>消息实时连接已断开</span>
      <el-button link type="primary" size="small" @click="socket.connect()">重新连接</el-button>
    </div>

    <div class="messages-layout">
      <nav class="channel-nav" aria-label="消息分类">
        <button
          v-for="item in channels"
          :key="item.key"
          type="button"
          class="channel-nav__item"
          :class="{ 'is-active': channel === item.key }"
          @click="selectChannel(item.key)"
        >
          <component :is="item.icon" :size="15" aria-hidden="true" />
          <span>{{ item.label }}</span>
          <span v-if="item.key === 'messages' && inbox.messages" class="channel-nav__count tabular">
            {{ inbox.messages > 99 ? '99+' : inbox.messages }}
          </span>
          <span v-else-if="item.key === 'notifications' && inbox.notifications" class="channel-nav__count tabular">
            {{ inbox.notifications > 99 ? '99+' : inbox.notifications }}
          </span>
        </button>

        <div class="channel-nav__tools">
          <button type="button" class="quiet-control channel-nav__tool" @click="blockDrawer = true">
            <ShieldBan :size="14" aria-hidden="true" />
            拉黑名单
          </button>
        </div>
      </nav>

      <!-- 私信：左会话列表，右对话窗口 -->
      <div v-if="channel === 'messages'" class="thread-layout" :class="{ 'thread-layout--open': conversationId > 0 }">
        <aside class="thread-sidebar" aria-label="会话列表">
          <div class="thread-sidebar__top">
            <div class="thread-sidebar__title">
              <h1 class="thread-sidebar__heading">私信</h1>
              <button
                type="button"
                class="quiet-control icon-btn"
                :disabled="!inbox.messages || busy"
                title="全部私信标为已读"
                aria-label="全部私信标为已读"
                @click="readConversations"
              >
                <CheckCheck :size="14" aria-hidden="true" />
              </button>
            </div>

            <el-input
              v-model="searchKeyword"
              size="small"
              placeholder="搜索同学昵称发起私聊…"
              clearable
              aria-label="按昵称搜索同学"
              @keydown.enter.prevent="runUserSearch"
            >
              <template #prefix><Search :size="14" aria-hidden="true" /></template>
            </el-input>
          </div>

          <div class="thread-sidebar__scroll">
            <template v-if="isSearching">
              <LoadState
                :loading="userSearch.loading.value"
                :error="userSearch.error.value"
                :empty="!searchCandidates.length"
                empty-text="未找到匹配的同学"
                @retry="runUserSearch"
              >
                <div class="conversation-list">
                  <button
                    v-for="user in searchCandidates"
                    :key="user.userId"
                    type="button"
                    class="conversation-link"
                    :disabled="busy"
                    @click="startChat(user)"
                  >
                    <UserAvatar :src="user.avatarUrl" :name="user.nickname" size="sm" />
                    <div class="conversation-info">
                      <div class="conversation-row-top">
                        <span class="conversation-peer">
                          {{ user.nickname || '同学' }}
                          <BadgeCheck v-if="user.verified" :size="13" class="verified-icon" aria-label="已实名" />
                        </span>
                        <MessageSquarePlus :size="14" class="conversation-action" aria-hidden="true" />
                      </div>
                      <span v-if="user.campus" class="conversation-preview">
                        <MapPin :size="11" style="vertical-align: -1px; margin-right: 2px" aria-hidden="true" />
                        {{ user.campus }}
                      </span>
                    </div>
                  </button>
                </div>
              </LoadState>
            </template>

            <template v-else>
              <LoadState
                :loading="conversations.loading.value && !conversations.data.value"
                :error="conversations.error.value"
                :empty="!conversations.data.value?.items?.length"
                empty-text="还没有私信"
                @retry="refreshConversations"
              >
                <div class="conversation-list">
                  <router-link
                    v-for="entry in conversations.data.value?.items ?? []"
                    :key="entry.id"
                    class="conversation-link"
                    :class="{ 'conversation-link--selected': entry.id === conversationId }"
                    :to="{ name: 'message-thread', params: { conversationId: entry.id } }"
                  >
                    <UserAvatar :src="entry.peerAvatarUrl" :name="entry.peerNickname" size="sm" />
                    <div class="conversation-info">
                      <div class="conversation-row-top">
                        <strong class="conversation-peer">{{ entry.peerNickname || '同学' }}</strong>
                        <span v-if="entry.lastMessageAt" class="conversation-time tabular">{{ formatRelativeTime(entry.lastMessageAt) }}</span>
                      </div>
                      <div class="conversation-row-bottom">
                        <span class="conversation-preview">{{ entry.lastMessagePreview || '暂无消息' }}</span>
                        <span v-if="entry.unreadCount" class="conversation-unread tabular">{{ entry.unreadCount > 99 ? '99+' : entry.unreadCount }}</span>
                      </div>
                    </div>
                  </router-link>
                </div>
                <PagePagination v-model="page" :total="conversations.data.value?.total" :size="conversations.data.value?.size" />
              </LoadState>
            </template>
          </div>
        </aside>

        <div class="thread-stage">
          <ChatThread
            v-if="conversationId > 0"
            :key="`${session.sessionVersion}:${conversationId}`"
            :conversation-id="conversationId"
            :block-revision="blockRevision"
            @changed="synchronize"
          />
          <div v-else class="stage-idle">
            <EmptyState text="选择左侧的会话开始查看" />
          </div>
        </div>
      </div>

      <!-- 任务、互动、系统：单列通知流 -->
      <div v-else class="notice-flow">
        <header class="notice-flow__head">
          <div class="notice-flow__title">
            <h1>{{ channelLabel }}</h1>
            <span v-if="inbox.notifications" class="muted tabular">{{ inbox.notifications }} 条未读</span>
          </div>
          <button
            type="button"
            class="quiet-control"
            :disabled="!inbox.notifications || busy"
            v-if="!filtered"
            @click="readNotices"
          >
            <CheckCheck :size="14" aria-hidden="true" />
            全部通知标为已读
          </button>
        </header>

        <form class="notice-filters" @submit.prevent="filterNotices()">
          <div role="group" aria-label="通知分类">
            <button
              v-for="(label, key) in categories" :key="key" type="button"
              class="filter-chip" :class="{ 'is-active': key === category }"
              :aria-pressed="key === category" @click="filterNotices(key)"
            >{{ label }}</button>
          </div>
          <el-checkbox :model-value="unread" @change="filterNotices(category, !unread)">只看未读</el-checkbox>
          <el-input v-model="search" maxlength="100" placeholder="搜索通知" aria-label="搜索通知" clearable @clear="filterNotices(category, unread, '')">
            <template #suffix><button type="submit" class="quiet-control" aria-label="搜索通知"><Search :size="15" /></button></template>
          </el-input>
        </form>

        <div ref="noticeScroll" class="notice-flow__scroll">
          <LoadState
            :loading="noticeFeed.loading.value && !noticeFeed.data.value"
            :error="noticeFeed.error.value"
            :empty="!channelNotices.length"
            :empty-text="filtered ? '没有符合条件的通知' : '还没有通知'"
            @retry="reloadChannel"
          >
            <section v-for="day in noticeDays" :key="day.key" class="notice-group">
              <p class="notice-group__label">{{ day.label }}</p>
              <article
                v-for="notice in day.items"
                :key="notice.id"
                class="notice-line"
                :class="{ 'notice-line--unread': !notice.readAt }"
              >
                <span class="notice-line__icon" aria-hidden="true">
                  <component :is="noticeIcon(notice)" :size="15" />
                </span>
                <div class="notice-line__main">
                  <strong class="notice-line__title">{{ notice.title }}</strong>
                  <p v-if="notice.content && notice.content !== notice.title" class="preserve-lines notice-line__body">
                    {{ notice.content }}
                  </p>
                  <div class="notice-line__foot">
                    <time v-if="notice.createdAt" :datetime="notice.createdAt" class="tabular">
                      {{ formatDateTime(notice.createdAt) }}
                    </time>
                    <button v-if="destination(notice)" type="button" class="notice-link" :disabled="busy" @click="readNotice(notice, true)">
                      {{ actionLabel(notice.relatedType) }}
                      <ArrowRight :size="12" aria-hidden="true" />
                    </button>
                    <el-popconfirm v-if="notice.id" title="删除这条通知？相关记录会保留。" confirm-button-text="删除" cancel-button-text="取消" @confirm="removeNotice(notice.id!)">
                      <template #reference><button class="notice-line__read" type="button" :disabled="busy">删除</button></template>
                    </el-popconfirm>
                    <button v-if="!notice.readAt" type="button" class="notice-line__read" :disabled="busy" @click="readNotice(notice)">
                      标为已读
                    </button>
                  </div>
                </div>
              </article>
            </section>
          </LoadState>
        </div>

        <PagePagination v-model="channelPage" :total="noticeFeed.data.value?.total" :size="noticeFeed.data.value?.size" />
      </div>
    </div>

    <BlockListDrawer v-model="blockDrawer" @changed="blockRevision++" />
  </section>
</template>

<style scoped>
.messages-banner {
  margin-bottom: 12px;
}

.messages-layout {
  display: grid;
  grid-template-columns: 168px minmax(0, 1fr);
  column-gap: 28px;
  max-width: 976px;
  margin-inline: auto;
  height: calc(100dvh - var(--header-offset, 60px) - 128px);
  min-height: 520px;
}

.channel-nav {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding-top: 2px;
}

.channel-nav__item {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 8px 10px;
  border: 1px solid transparent;
  border-radius: var(--radius-control);
  background: transparent;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  text-align: left;
  transition: background-color var(--transition-fast), color var(--transition-fast);
}

.channel-nav__item:hover {
  background: var(--color-surface-hover);
  color: var(--color-text);
}

.channel-nav__item.is-active {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  font-weight: 600;
}

.channel-nav__count {
  margin-left: auto;
  min-width: 18px;
  height: 17px;
  padding: 0 5px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 0.68rem;
  font-weight: 700;
  color: var(--color-text-on-primary);
  background: var(--color-brand);
  border-radius: var(--radius-badge);
}

.channel-nav__tools {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--color-divider);
}

.channel-nav__tool {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  width: 100%;
  font-size: var(--font-size-xs);
}

/* 私信：248 的会话列 + 受限宽度的对话区 */
.thread-layout {
  display: grid;
  grid-template-columns: 248px minmax(0, 1fr);
  min-height: 0;
  border-left: 1px solid var(--color-divider);
}

.thread-sidebar {
  display: flex;
  flex-direction: column;
  min-height: 0;
  padding: 0 16px 0 18px;
}

.thread-sidebar__top {
  display: grid;
  gap: 10px;
  padding-bottom: 10px;
}

.thread-sidebar__title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.thread-sidebar__heading {
  margin: 0;
  font-size: 1.05rem;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: var(--color-text);
}

.thread-sidebar__scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 2px 4px 12px 0;
}

.thread-stage {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  padding-left: 18px;
}

.stage-idle {
  flex: 1;
  display: grid;
  place-items: center;
}

.icon-btn {
  min-height: 28px;
  padding: 4px 8px;
}

.icon-btn:disabled {
  opacity: 0.45;
}

.conversation-list {
  display: grid;
  gap: 2px;
}

.conversation-link {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 8px 10px;
  border-radius: var(--radius-control);
  border: 1px solid transparent;
  background: transparent;
  text-align: left;
  transition: background-color var(--transition-fast), border-color var(--transition-fast);
}

.conversation-link:hover {
  background: var(--color-surface-hover);
}

.conversation-link--selected {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
}

.conversation-info {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 3px;
}

.conversation-row-top,
.conversation-row-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.conversation-peer {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--font-size-sm);
  color: var(--color-text);
}

.verified-icon {
  color: var(--color-success-text);
  flex-shrink: 0;
}

.conversation-action {
  color: var(--color-brand);
  flex-shrink: 0;
}

.conversation-time {
  font-size: 0.72rem;
  color: var(--color-text-muted);
  flex-shrink: 0;
}

.conversation-preview {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.conversation-unread {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 0.7rem;
  font-weight: 700;
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  border-radius: var(--radius-badge);
  flex-shrink: 0;
}

/* 通知流：单列，行宽控制在阅读舒适区间 */
.notice-flow {
  display: flex;
  flex-direction: column;
  min-height: 0;
  padding-left: 20px;
  border-left: 1px solid var(--color-divider);
}

.notice-flow__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 2px 0 12px;
}

.notice-flow__title {
  display: flex;
  align-items: baseline;
  gap: 8px;
  min-width: 0;
}

.notice-flow__title h1 {
  margin: 0;
  font-size: 1.15rem;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: var(--color-text);
}

.notice-filters {
  display: flex;
  align-items: center;
  gap: 8px 16px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}
.notice-filters > div:first-child { display: flex; gap: 4px; }
.notice-filters .el-input { flex: 1; min-width: 160px; }
.notice-filters .el-checkbox { margin: 0; }
.notice-flow__scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 6px;
}

.notice-group + .notice-group {
  margin-top: 18px;
}

.notice-group__label {
  position: sticky;
  top: 0;
  z-index: 1;
  margin: 0;
  padding: 8px 0 4px;
  background: var(--color-surface);
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

/* 一条通知就是「图标 + 一句说清发生了什么 + 时间和动作」 */
.notice-line {
  display: grid;
  grid-template-columns: 20px minmax(0, 1fr);
  gap: 12px;
  padding: 13px 2px;
}

.notice-line + .notice-line {
  border-top: 1px solid var(--color-divider);
}

.notice-line__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 22px;
  color: var(--color-text-muted);
}

.notice-line--unread .notice-line__icon {
  color: var(--color-brand);
}

.notice-line__main {
  display: grid;
  gap: 3px;
  min-width: 0;
}

.notice-line__title {
  font-size: var(--font-size-base);
  font-weight: 500;
  line-height: 1.45;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.notice-line--unread .notice-line__title {
  font-weight: 700;
}

.notice-line__body {
  overflow-wrap: anywhere;
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.6;
  color: var(--color-text-secondary);
  overflow: hidden;
}

.notice-line__foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 14px;
  margin-top: 2px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.notice-link,
.notice-line__read {
  border: 0;
  background: none;
  cursor: pointer;
  min-height: 28px;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 0;
  font-size: var(--font-size-xs);
  color: var(--color-brand);
}

.notice-line__read {
  color: var(--color-text-muted);
}

.notice-link:hover,
.notice-line__read:hover { text-decoration: underline; }
.notice-line__read:disabled {
  opacity: 0.5;
}

@media (max-width: 980px) {
  .messages-layout {
    grid-template-columns: 150px minmax(0, 1fr);
    column-gap: 20px;
  }

  .thread-layout {
    grid-template-columns: 220px minmax(0, 1fr);
  }
}

@media (max-width: 780px) {
  .messages-layout {
    grid-template-columns: minmax(0, 1fr);
    height: auto;
    min-height: 0;
  }

  .channel-nav {
    flex-direction: row;
    flex-wrap: wrap;
    gap: 6px;
    padding-bottom: 10px;
  }

  .channel-nav__item {
    width: auto;
  }

  .channel-nav__tools {
    display: none;
  }

  .thread-layout {
    grid-template-columns: minmax(0, 1fr);
    border-left: none;
    height: calc(100dvh - var(--header-offset, 60px) - 200px);
    min-height: 420px;
  }

  .thread-layout--open .thread-sidebar,
  .thread-layout:not(.thread-layout--open) .thread-stage {
    display: none;
  }

  .thread-sidebar {
    padding: 0;
  }

  .thread-stage {
    padding-left: 0;
  }

  .notice-line__foot { gap: 2px 10px; }
  .notice-line__foot time { font-size: 0.72rem; }

  .notice-flow {
    padding-left: 0;
    border-left: none;
  }
}
</style>
