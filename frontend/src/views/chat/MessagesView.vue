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
import { listNotifications, markAllNotificationsRead, markNotificationRead } from '@/api/notification'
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
type GroupKey = 'all' | 'task' | 'community' | 'system'

/**
 * 消息 = 私聊 + 站内通知，同一份会话列表。通知是一条普通会话，按最近活动时间
 * 与其他对话一起排序，不置顶；选中哪条右侧才显示哪条，默认什么都不选。
 */
const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const inbox = useInboxStore()
const socket = useChatConnection()
const notifications = useNotificationStore()

const conversationId = computed(() => Number(route.params.conversationId) || 0)
const showingNotifications = computed(() => route.name === 'message-notifications')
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
/** 列表里的「通知」行要一条能代表它的最新通知：标题作摘要、时间参与排序。 */
const noticeHead = useRequest<Awaited<ReturnType<typeof listNotifications>>>()
const refreshNoticeHead = () => noticeHead.load(() => listNotifications({ page: 1, size: 1 }))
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

type InboxItem =
  | { key: string; sortAt: number; kind: 'notice' }
  | { key: string; sortAt: number; kind: 'conversation'; entry: Schema<'ConversationView'> }

function activityTime(value?: string) {
  if (!value) return 0
  const time = new Date(value).getTime()
  return Number.isNaN(time) ? 0 : time
}

const inboxEntries = computed<InboxItem[]>(() => {
  const items: InboxItem[] = []
  const latest = noticeHead.data.value?.items?.[0]
  if (page.value === 1 && latest) {
    items.push({ key: 'notice', kind: 'notice', sortAt: activityTime(latest.createdAt) })
  }
  for (const entry of conversations.data.value?.items ?? []) {
    items.push({ key: `conversation-${entry.id}`, kind: 'conversation', entry, sortAt: activityTime(entry.lastMessageAt) })
  }
  return items.sort((a, b) => b.sortAt - a.sortAt)
})

const noticePreview = computed(() => noticeHead.data.value?.items?.[0])
const retryInbox = () => Promise.all([refreshConversations(), refreshNoticeHead()])
const noticeUnread = computed(() => inbox.notifications)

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
watch([noticePage, noticeGroup], () => Promise.all([reloadNotices(), refreshNoticeHead()]), { immediate: true })
watch(() => socket.synchronization, synchronize)
watch(() => socket.latest, frame => {
  if (frame?.type === 'MESSAGE') synchronize()
})
watch(() => notifications.revision, () => {
  void reloadNotices()
  void refreshNoticeHead()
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

/** 单条已读：就地更新这一条，并把未读计数收回。 */
async function readNotice(notice: Notification) {
  if (!notice.id || notice.readAt) return
  await run(async () => {
    const updated = await markNotificationRead(notice.id!)
    const items = noticeFeed.data.value?.items
    const target = items?.find(item => item.id === notice.id)
    if (target) target.readAt = updated.readAt ?? new Date().toISOString()
    await Promise.all([inbox.refreshNotifications(), refreshNoticeHead()])
  })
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

    <div class="messages-frame" :class="{ 'messages-frame--has-active': stageOpen || conversationId > 0 }">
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
            <LoadState
              :loading="(conversations.loading.value && !conversations.data.value) || (noticeHead.loading.value && !noticeHead.data.value)"
              :error="conversations.error.value || noticeHead.error.value"
              :empty="!inboxEntries.length"
              empty-text="还没有会话"
              @retry="retryInbox"
            >
              <div class="conversation-list">
                <template v-for="item in inboxEntries" :key="item.key">
                  <router-link
                    v-if="item.kind === 'notice'"
                    class="conversation-link"
                    :class="{ 'conversation-link--selected': showingNotifications }"
                    :to="{ name: 'message-notifications' }"
                  >
                    <span class="notice-avatar" aria-hidden="true"><Bell :size="16" /></span>
                    <div class="conversation-info">
                      <div class="conversation-row-top">
                        <strong class="conversation-peer">通知</strong>
                        <span v-if="noticePreview?.createdAt" class="conversation-time tabular">
                          {{ formatRelativeTime(noticePreview.createdAt) }}
                        </span>
                      </div>
                      <div class="conversation-row-bottom">
                        <span class="conversation-preview">{{ noticePreview?.title || '任务、社区与系统消息' }}</span>
                        <span v-if="noticeUnread" class="conversation-unread tabular">{{ noticeUnread > 99 ? '99+' : noticeUnread }}</span>
                      </div>
                    </div>
                  </router-link>

                  <router-link
                    v-else
                    class="conversation-link"
                    :class="{ 'conversation-link--selected': item.entry.id === conversationId }"
                    :to="{ name: 'message-thread', params: { conversationId: item.entry.id } }"
                  >
                    <UserAvatar :src="item.entry.peerAvatarUrl" :name="item.entry.peerNickname" size="sm" />
                    <div class="conversation-info">
                      <div class="conversation-row-top">
                        <strong class="conversation-peer">{{ item.entry.peerNickname || '同学' }}</strong>
                        <span v-if="item.entry.lastMessageAt" class="conversation-time tabular">{{ formatRelativeTime(item.entry.lastMessageAt) }}</span>
                      </div>
                      <div class="conversation-row-bottom">
                        <span class="conversation-preview">{{ item.entry.lastMessagePreview || '暂无消息' }}</span>
                        <span v-if="item.entry.unreadCount" class="conversation-unread tabular">{{ item.entry.unreadCount > 99 ? '99+' : item.entry.unreadCount }}</span>
                      </div>
                    </div>
                  </router-link>
                </template>
              </div>
              <PagePagination v-model="page" :total="conversations.data.value?.total" :size="conversations.data.value?.size" />
            </LoadState>
          </template>
        </div>
      </aside>

      <div class="messages-stage">
        <!-- 通知：按日期分段的通知流，单条也可以标为已读 -->
        <div v-if="showingNotifications" class="notice-pane">
          <header class="notice-pane__head">
            <router-link class="notice-pane__back" :to="{ name: 'messages' }" aria-label="返回会话列表">
              <ArrowLeft :size="17" aria-hidden="true" />
            </router-link>
            <div class="notice-pane__title">
              <h2>通知</h2>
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
                  <button
                    v-else-if="notice.id && !notice.readAt"
                    type="button"
                    class="action-link notice-entry__read"
                    :disabled="busy"
                    @click="readNotice(notice)"
                  >
                    标为已读
                  </button>
                  <div class="notice-entry__actions">
                    <router-link
                      v-if="destination(notice)"
                      class="action-link"
                      :to="destination(notice)!"
                      @click="readNotice(notice)"
                    >
                      {{ actionLabel(notice.relatedType) }}
                      <ArrowRight :size="13" aria-hidden="true" />
                    </router-link>
                    <button
                      v-if="notice.id && !notice.readAt && notice.content && notice.content !== notice.title"
                      type="button"
                      class="action-link"
                      :disabled="busy"
                      @click="readNotice(notice)"
                    >
                      标为已读
                    </button>
                  </div>
                </article>
              </section>
            </LoadState>
          </div>

          <PagePagination v-model="noticePage" :total="noticeFeed.data.value?.total" :size="noticeFeed.data.value?.size" />
        </div>

        <div v-else-if="!conversationId" class="stage-idle">
          <EmptyState text="选择左侧的会话开始查看" />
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
  grid-template-columns: 272px minmax(0, 1fr);
  height: calc(100dvh - var(--header-offset, 60px) - 128px);
  min-height: 460px;
}

.messages-sidebar {
  display: flex;
  flex-direction: column;
  min-height: 0;
  padding: 6px 18px 0 0;
  border-right: 1px solid var(--color-divider);
}

.messages-sidebar__top {
  display: grid;
  gap: 10px;
  padding: 0 0 10px;
}

.messages-sidebar__title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.messages-sidebar__heading {
  margin: 0;
  font-size: 1.15rem;
  font-weight: 700;
  letter-spacing: -0.01em;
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
  padding: 2px 12px 12px 0;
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

.notice-avatar {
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
  padding-left: 20px;
}

.stage-idle {
  flex: 1;
  display: grid;
  place-items: center;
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
  margin-top: 20px;
}

.notice-day__label {
  position: sticky;
  top: 0;
  z-index: 1;
  margin: 0;
  padding: 10px 0 4px;
  background: var(--color-surface);
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.notice-entry {
  position: relative;
  display: grid;
  gap: 4px;
  padding: 13px 0;
}

.notice-entry + .notice-entry {
  border-top: 1px solid var(--color-divider);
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

.notice-entry__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 16px;
}

.notice-entry__actions a,
.notice-entry__actions button {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: var(--font-size-xs);
  color: var(--color-brand);
}

.notice-entry__actions button {
  padding: 0;
}

.notice-entry__actions button:disabled {
  opacity: 0.5;
}

.notice-entry__read {
  justify-self: start;
  padding: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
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
