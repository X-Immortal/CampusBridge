<script setup lang="ts">
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { RouteLocationRaw } from 'vue-router'
import {
  ArrowLeft, ArrowRight, BadgeCheck, Bell, CheckCheck, ClipboardList, MapPin,
  MessageSquare, MessageSquarePlus, Search, ShieldAlert, ShieldBan
} from '@lucide/vue'
import { searchUsers } from '@/api/account'
import { createConversation, listConversations, markAllConversationsRead } from '@/api/chat'
import { listNotifications, markAllNotificationsRead } from '@/api/notification'
import type { Schema } from '@/api/types'
import { formatDateTime, formatRelativeTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { useChatConnection } from '@/stores/chat-connection'
import { useInboxStore } from '@/stores/inbox'
import { useNotificationStore } from '@/stores/notification'
import { useSessionStore } from '@/stores/session'
import BlockListDrawer from '@/components/chat/BlockListDrawer.vue'
import ChatThread from '@/components/chat/ChatThread.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

type Notification = Schema<'NotificationView'>
type NotificationType = NonNullable<Notification['type']>
type GroupKey = 'all' | 'task' | 'community' | 'system'

/**
 * 消息 = 私聊 + 服务通知，合成一个收件箱。左列是会话，置顶「服务通知」，
 * 右侧按选中的会话切换：通知窗口按日期分段，私聊就是一个对话窗口。
 */
const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const inbox = useInboxStore()
const socket = useChatConnection()
const notifications = useNotificationStore()

const conversationId = computed(() => Number(route.params.conversationId) || 0)
const showingNotifications = computed(() => !conversationId.value)
/** 窄屏下一次只显示一栏：进入通知窗口或某个对话后，会话列表让位。 */
const stageOpen = computed(() => conversationId.value > 0 || route.name === 'message-notifications')

const page = ref(1)
const noticePage = computed({
  get: () => Math.max(1, Math.floor(Number(route.query.page) || 1)),
  set: value => { void router.replace({ query: { ...route.query, page: value > 1 ? value : undefined } }) }
})
const noticeGroup = computed<GroupKey>(() =>
  ['task', 'community', 'system'].includes(String(route.query.group)) ? route.query.group as GroupKey : 'all')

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

const groupTypeMap: Record<Exclude<GroupKey, 'all'>, NotificationType[]> = {
  task: [
    'DIRECT_ACCEPTED', 'APPLICATION_CREATED', 'APPLICATION_ACCEPTED', 'APPLICATION_REJECTED',
    'PROOF_SUBMITTED', 'COMPLETION_CONFIRMED', 'COMPLETION_REJECTED',
    'CONFIRMATION_TIMEOUT_REMINDER', 'CONFIRMATION_TIMEOUT_COMPLETED',
    'OPEN_TIMEOUT_REMINDER', 'OPEN_TIMEOUT_CANCELLED',
    'PROVIDER_WITHDRAWN', 'FULFILLMENT_COMPLETED', 'DISPUTE_OPENED', 'DISPUTE_RESOLVED', 'REVIEW_RECEIVED'
  ],
  community: ['POST_REPLY', 'REPLY_PINNED'],
  system: ['USER_FOLLOWED', 'CONTENT_REVIEWED', 'REPORT_RESOLVED', 'VERIFICATION_REVIEWED', 'ACCOUNT_DISABLED', 'ACCOUNT_ENABLED', 'WELCOME']
}

const groupTabs: { key: GroupKey; label: string; icon: typeof Bell }[] = [
  { key: 'all', label: '全部', icon: Bell },
  { key: 'task', label: '任务', icon: ClipboardList },
  { key: 'community', label: '社区', icon: MessageSquare },
  { key: 'system', label: '系统', icon: ShieldAlert }
]

const refreshConversations = () => conversations.load(() => listConversations({ page: page.value }))

function synchronize() {
  clearTimeout(refreshTimer)
  refreshTimer = setTimeout(() => void refreshConversations(), 100)
}

const reloadNotices = () => noticeFeed.load(() => listNotifications({
  types: noticeGroup.value === 'all' ? undefined : groupTypeMap[noticeGroup.value],
  page: noticePage.value
}))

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
watch([noticePage, noticeGroup], reloadNotices, { immediate: true })
watch(() => socket.synchronization, synchronize)
watch(() => socket.latest, frame => {
  if (frame?.type === 'MESSAGE') synchronize()
})
watch(() => notifications.revision, () => { void reloadNotices() })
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

function selectGroup(next: GroupKey) {
  void router.replace({ query: { ...route.query, group: next === 'all' ? undefined : next, page: undefined } })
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
  }, '全部会话已标为已读')
}

async function readNotices() {
  await run(async () => {
    await markAllNotificationsRead()
    await Promise.all([reloadNotices(), inbox.refreshNotifications()])
  }, '全部通知已标为已读')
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
    POST: { name: 'post-detail', params: { postId: id } },
    TASK: { name: 'task-detail', params: { taskId: id } },
    FULFILLMENT: { name: 'fulfillment-detail', params: { fulfillmentId: id } },
    DISPUTE: { name: 'dispute-detail', params: { disputeId: id } },
    REPORT: { name: 'report-decision', params: { reportId: id } }
  } as const
  const target = targets[type]
  return router.hasRoute(target.name) ? target : undefined
}

/** 通知按日期分段，同一天的通知归在同一个小标题下。 */
const noticeDays = computed(() => {
  const groups: { key: string; label: string; items: Notification[] }[] = []
  for (const notice of noticeFeed.data.value?.items ?? []) {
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
</script>

<template>
  <section class="page-detail messages-page">
    <div v-if="socket.state === 'disconnected'" class="status-banner status-banner--warning messages-banner">
      <span>消息实时连接已断开</span>
      <el-button link type="primary" size="small" @click="socket.connect()">重新连接</el-button>
    </div>

    <div class="messages-frame" :class="{ 'messages-frame--has-active': stageOpen }">
      <aside class="messages-sidebar" aria-label="会话列表">
        <div class="messages-sidebar__top">
          <div class="messages-sidebar__title">
            <h1 class="messages-sidebar__heading">消息</h1>
            <div class="messages-sidebar__tools">
              <button
                type="button"
                class="quiet-control icon-btn"
                :disabled="!inbox.messages || busy"
                title="全部会话已读"
                aria-label="全部会话已读"
                @click="readConversations"
              >
                <CheckCheck :size="14" aria-hidden="true" />
              </button>
              <button
                type="button"
                class="quiet-control icon-btn"
                title="拉黑名单"
                aria-label="拉黑名单"
                @click="blockDrawer = true"
              >
                <ShieldBan :size="14" aria-hidden="true" />
              </button>
            </div>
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

        <div class="messages-sidebar__scroll">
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
            <router-link
              class="conversation-link conversation-link--pinned"
              :class="{ 'conversation-link--selected': showingNotifications }"
              :to="{ name: 'message-notifications' }"
            >
              <span class="pinned-avatar" aria-hidden="true"><Bell :size="16" /></span>
              <div class="conversation-info">
                <div class="conversation-row-top">
                  <strong class="conversation-peer">服务通知</strong>
                </div>
                <div class="conversation-row-bottom">
                  <span class="conversation-preview">任务、社区与系统消息</span>
                  <span v-if="inbox.notifications" class="conversation-unread tabular">
                    {{ inbox.notifications > 99 ? '99+' : inbox.notifications }}
                  </span>
                </div>
              </div>
            </router-link>

            <LoadState
              :loading="conversations.loading.value && !conversations.data.value"
              :error="conversations.error.value"
              :empty="!conversations.data.value?.items?.length"
              empty-text="暂无私聊会话"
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

      <div class="messages-stage">
        <!-- 服务通知：一个按日期分段的通知窗口 -->
        <div v-if="showingNotifications" class="notice-pane">
          <header class="notice-pane__head">
            <router-link class="notice-pane__back" :to="{ name: 'messages' }" aria-label="返回会话列表">
              <ArrowLeft :size="17" aria-hidden="true" />
            </router-link>
            <div class="notice-pane__title">
              <h2>服务通知</h2>
              <span v-if="inbox.notifications" class="muted tabular">{{ inbox.notifications }} 条未读</span>
            </div>
            <button
              type="button"
              class="quiet-control"
              :disabled="!inbox.notifications || busy"
              @click="readNotices"
            >
              <CheckCheck :size="14" aria-hidden="true" />
              全部已读
            </button>
          </header>

          <div class="mine-chips notice-pane__filters" role="group" aria-label="按来源筛选">
            <button
              v-for="tab in groupTabs"
              :key="tab.key"
              type="button"
              class="filter-chip"
              :class="{ 'is-active': noticeGroup === tab.key }"
              :aria-pressed="noticeGroup === tab.key"
              @click="selectGroup(tab.key)"
            >
              {{ tab.label }}
            </button>
          </div>

          <div class="notice-pane__scroll">
            <LoadState
              :loading="noticeFeed.loading.value && !noticeFeed.data.value"
              :error="noticeFeed.error.value"
              :empty="!noticeFeed.data.value?.items?.length"
              empty-text="暂无通知"
              @retry="reloadNotices"
            >
              <section v-for="day in noticeDays" :key="day.key" class="notice-day">
                <p class="notice-day__label">{{ day.label }}</p>
                <article v-for="notice in day.items" :key="notice.id" class="notice-entry" :class="{ 'notice-entry--unread': !notice.readAt }">
                  <div class="notice-entry__head">
                    <span v-if="!notice.readAt" class="unread-dot" aria-label="未读" />
                    <strong class="notice-entry__title">{{ notice.title }}</strong>
                    <time
                      v-if="notice.createdAt"
                      :datetime="notice.createdAt"
                      :title="formatDateTime(notice.createdAt)"
                      class="notice-entry__time tabular"
                    >
                      {{ formatRelativeTime(notice.createdAt) }}
                    </time>
                  </div>
                  <p v-if="notice.content && notice.content !== notice.title" class="preserve-lines notice-entry__content">
                    {{ notice.content }}
                  </p>
                  <router-link v-if="destination(notice)" class="action-link notice-entry__link" :to="destination(notice)!">
                    {{ actionLabel(notice.relatedType) }}
                    <ArrowRight :size="13" aria-hidden="true" />
                  </router-link>
                </article>
              </section>
            </LoadState>
          </div>

          <PagePagination v-model="noticePage" :total="noticeFeed.data.value?.total" :size="noticeFeed.data.value?.size" />
        </div>

        <!-- 私聊：一个对话窗口 -->
        <ChatThread
          v-else
          :key="`${session.sessionVersion}:${conversationId}`"
          :conversation-id="conversationId"
          :block-revision="blockRevision"
          @changed="synchronize"
        />
      </div>
    </div>

    <BlockListDrawer v-model="blockDrawer" @changed="blockRevision++" />
  </section>
</template>

<style scoped>
.messages-banner {
  margin-bottom: 12px;
}

.messages-frame {
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  height: calc(100dvh - var(--header-offset, 60px) - 128px);
  min-height: 480px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  overflow: hidden;
}

.messages-sidebar {
  display: flex;
  flex-direction: column;
  min-height: 0;
  border-right: 1px solid var(--color-border-soft);
}

.messages-sidebar__top {
  display: grid;
  gap: 10px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--color-border-soft);
}

.messages-sidebar__title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.messages-sidebar__heading {
  margin: 0;
  font-size: var(--font-size-lg);
  font-weight: 700;
  color: var(--color-text);
}

.messages-sidebar__tools {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.icon-btn {
  min-height: 28px;
  padding: 4px 8px;
}

.icon-btn:disabled {
  opacity: 0.45;
}

.messages-sidebar__scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 8px;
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
  padding: 9px 10px;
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

.conversation-link--pinned {
  margin-bottom: 6px;
  border-bottom: 1px solid var(--color-divider);
  border-radius: var(--radius-control) var(--radius-control) 0 0;
}

.pinned-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  border-radius: var(--radius-control);
  background: var(--color-brand-soft);
  color: var(--color-brand);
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

.messages-stage {
  position: relative;
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.notice-pane {
  display: flex;
  flex-direction: column;
  min-height: 0;
  height: 100%;
}

.notice-pane__head {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 20px 10px;
}

.notice-pane__back {
  display: none;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: var(--radius-sm);
  color: var(--color-text-secondary);
}

.notice-pane__back:hover {
  background: var(--color-surface-subtle);
}

.notice-pane__title {
  display: flex;
  flex: 1;
  align-items: baseline;
  gap: 8px;
  min-width: 0;
}

.notice-pane__title h2 {
  margin: 0;
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
}

.notice-pane__filters {
  padding: 0 20px 10px;
}

.notice-pane__scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 0 20px 16px;
}

.notice-day + .notice-day {
  margin-top: 18px;
}

.notice-day__label {
  position: sticky;
  top: 0;
  margin: 0 0 6px;
  padding: 4px 0;
  background: var(--color-surface);
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.notice-entry {
  display: grid;
  gap: 5px;
  padding: 12px 14px;
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border-soft);
}

.notice-entry + .notice-entry {
  margin-top: 8px;
}

.notice-entry--unread {
  background: var(--color-surface-subtle);
  border-color: var(--color-brand-border);
}

.notice-entry__head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.unread-dot {
  width: 7px;
  height: 7px;
  border-radius: var(--radius-dot);
  background: var(--color-brand);
  flex-shrink: 0;
}

.notice-entry__title {
  flex: 1;
  min-width: 0;
  font-size: var(--font-size-sm);
  font-weight: 650;
  color: var(--color-text);
}

.notice-entry__time {
  flex-shrink: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.notice-entry__content {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.6;
  color: var(--color-text-secondary);
}

.notice-entry__link {
  justify-self: start;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: var(--font-size-xs);
  color: var(--color-brand);
}

@media (max-width: 780px) {
  .messages-frame {
    grid-template-columns: 1fr;
    height: calc(100dvh - var(--header-offset, 60px) - 72px);
    min-height: 400px;
  }

  .messages-frame--has-active .messages-sidebar,
  .messages-frame:not(.messages-frame--has-active) .messages-stage {
    display: none;
  }

  .messages-sidebar {
    border-right: none;
  }

  .notice-pane__back {
    display: inline-flex;
  }
}
</style>
