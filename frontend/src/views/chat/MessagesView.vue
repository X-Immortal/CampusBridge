<script setup lang="ts">
import { computed, nextTick, onScopeDispose, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import type { RouteLocationRaw } from 'vue-router'
import {
  BadgeCheck, Bell, CheckCheck, ClipboardList, Inbox, MapPin, MoreHorizontal,
  MessageSquare, MessageSquarePlus, Search, ShieldBan
} from '@lucide/vue'
import { ElMessageBox } from 'element-plus'
import { followUser, searchUsers } from '@/api/account'
import { createConversation, listConversations, markAllConversationsRead } from '@/api/chat'
import { deleteNotification, listNotifications, markAllNotificationsRead, markNotificationRead } from '@/api/notification'
import type { Schema } from '@/api/types'
import { formatRelativeTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { useChatConnection } from '@/stores/chat-connection'
import { useInboxStore } from '@/stores/inbox'
import { useNotificationStore } from '@/stores/notification'
import { useSessionStore } from '@/stores/session'
import BlockListDrawer from '@/components/chat/BlockListDrawer.vue'
import ChatThread from '@/components/chat/ChatThread.vue'
import MessageSidebar from '@/components/chat/MessageSidebar.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import ChatAvatar from '@/components/chat/ChatAvatar.vue'
import NotificationItem from '@/components/chat/NotificationItem.vue'

type Notification = Schema<'NotificationView'>
type Channel = keyof typeof channels
const channels = {
  messages: { label: '私信', icon: MessageSquare },
  notifications: { label: '通知', icon: Bell }
}
const categories = {
  all: { name: '全部', label: '全部通知', icon: Inbox },
  task: { name: '任务', label: '任务进展', icon: ClipboardList },
  social: { name: '互动', label: '社区互动', icon: MessageSquare },
  system: { name: '系统', label: '系统通知', icon: Bell }
}
const categoryFilters = { task: 'TASK', social: 'SOCIAL', system: 'SYSTEM' } as const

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
const search = ref('')
const readAllDisabledReason = computed(() => {
  if (!inbox.notifications) return '没有未读通知'
  if (category.value !== 'all') return '请在「全部通知」中标记全部已读'
  if (keyword.value || search.value.trim()) return '清空搜索后可全部标为已读'
  return ''
})
const emptyNoticeText = computed(() => {
  if (keyword.value) return '没有符合条件的通知'
  return unread.value ? '没有未读通知' : '还没有通知'
})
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
    category: category.value === 'all' ? undefined : categoryFilters[category.value],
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
  if (next === channel.value) return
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
    notifications.synchronize()
  }, '全部通知已标为已读')
}

async function readNotice(notice: Notification, reply = false) {
  if (!notice.id || busy.value) return
  const target = destination(notice, reply)
  if (!notice.readAt) {
    const ok = await run(() => markNotificationRead(notice.id!))
    if (!ok) return
    notifications.synchronize()
  }
  if (target) await router.push(target)
}

async function follow(notice: Notification) {
  const actorId = notice.actor?.id
  if (!actorId || !notice.actor?.canFollow) return
  await run(async () => {
    await followUser(actorId)
    if (!notice.readAt && notice.id) await markNotificationRead(notice.id)
  })
  notifications.synchronize()
}

async function removeNotice(id: number) {
  const confirmed = await ElMessageBox.confirm('删除这条通知？相关记录会保留。', '删除通知', {
    confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning'
  }).then(() => true, () => false)
  if (!confirmed) return
  await run(async () => {
    await deleteNotification(id)
    notifications.synchronize()
  }, '通知已删除')
}

function destination(notice: Notification, reply = false): RouteLocationRaw | undefined {
  if (notice.targetUnavailable || ['WELCOME', 'ACCOUNT_ENABLED', 'ACCOUNT_DISABLED'].includes(notice.type ?? '')) return
  const id = notice.relatedId
  const type = notice.relatedType
  if (!id || !type || type === 'REVIEW' || type === 'CONTENT_REVIEW') return undefined
  const targets = {
    USER: { name: 'user-profile', params: { userId: id } },
    VERIFICATION: { name: 'account', query: { section: 'verification' } },
    POST: {
      name: 'post-detail', params: { postId: id },
      query: { reply: notice.reply?.id, compose: reply && notice.reply?.canReply ? '1' : undefined },
      hash: notice.type === 'CONTENT_REVIEWED' ? '' : '#post-replies'
    },
    TASK: { name: 'task-detail', params: { taskId: id } },
    FULFILLMENT: { name: 'fulfillment-detail', params: { fulfillmentId: id } },
    DISPUTE: { name: 'dispute-detail', params: { disputeId: id } },
    REPORT: { name: 'report-decision', params: { reportId: id } }
  } as const
  const target = targets[type]
  return router.hasRoute(target.name) ? target : undefined
}

const unreadCounts = computed(() => ({ messages: inbox.messages, notifications: inbox.notifications }))
</script>

<template>
  <section class="messages-page">
    <div v-if="socket.state === 'disconnected'" class="status-banner status-banner--warning messages-banner">
      <span>消息实时连接已断开</span>
      <el-button link type="primary" size="small" @click="socket.connect()">重新连接</el-button>
    </div>

    <div class="messages-layout" :class="{ 'has-thread': conversationId, 'has-notices': channel === 'notifications' }">
      <MessageSidebar :channel="channel">
        <template #channels>
          <nav class="channel-nav" aria-label="消息分类">
            <button
              v-for="(item, key) in channels" :key="key" type="button" class="channel-nav__item"
              :aria-pressed="channel === key" @click="selectChannel(key)"
            >
              <component :is="item.icon" class="channel-nav__icon" :size="22" :stroke-width="1.85" aria-hidden="true" />
              {{ item.label }}
              <span v-if="unreadCounts[key]" class="channel-nav__count tabular">
                {{ unreadCounts[key] > 99 ? '99+' : unreadCounts[key] }}
              </span>
            </button>
          </nav>
        </template>

        <template v-if="channel === 'messages'">
          <div class="thread-sidebar__top">
            <el-input
              v-model="searchKeyword"
              placeholder="搜索同学昵称"
              clearable
              aria-label="按昵称搜索同学"
              @keydown.enter.prevent="runUserSearch"
            >
              <template #prefix><Search :size="16" aria-hidden="true" /></template>
            </el-input>
            <el-dropdown trigger="click" placement="bottom-end">
              <button type="button" class="list-action" aria-label="更多私信操作"><MoreHorizontal :size="20" /></button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item :disabled="!inbox.messages || busy" @click="readConversations">
                    <CheckCheck :size="15" />全部私信标为已读
                  </el-dropdown-item>
                  <el-dropdown-item @click="blockDrawer = true"><ShieldBan :size="15" />黑名单</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>

          <div class="thread-sidebar__scroll" aria-label="会话列表">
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
                    <ChatAvatar :src="user.avatarUrl" :name="user.nickname" :user-id="user.userId" />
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
                    <ChatAvatar :src="entry.peerAvatarUrl" :name="entry.peerNickname" :user-id="entry.peerUserId" />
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
                <el-pagination
                  v-if="(conversations.data.value?.total ?? 0) > (conversations.data.value?.size ?? 20)"
                  v-model:current-page="page" size="small" layout="prev, pager, next" :pager-count="5"
                  :total="conversations.data.value?.total" :page-size="conversations.data.value?.size"
                />
              </LoadState>
            </template>
          </div>
        </template>
        <div v-else class="notice-categories" role="group" aria-label="通知分类">
          <button
            v-for="(item, key) in categories" :key="key" type="button"
            class="category" :class="{ 'is-active': key === category }"
            :aria-pressed="key === category" @click="filterNotices(key)"
          >
            <component :is="item.icon" :size="17" aria-hidden="true" />
            <span class="category-label">{{ item.label }}</span>
            <span class="category-short">{{ item.name }}</span>
            <span v-if="key !== 'all' && inbox.noticeCounts[key]" class="category-count tabular">
              {{ (inbox.noticeCounts[key] ?? 0) > 99 ? '99+' : inbox.noticeCounts[key] }}
            </span>
          </button>
        </div>
      </MessageSidebar>

      <div v-if="channel === 'messages'" class="thread-stage">
        <ChatThread
          v-if="conversationId > 0"
          :key="`${session.sessionVersion}:${conversationId}`"
          :conversation-id="conversationId"
          :block-revision="blockRevision"
          @changed="synchronize"
        />
        <div v-else class="stage-idle">
          <MessageSquare :size="38" :stroke-width="1.4" aria-hidden="true" />
          <span>选择会话开始聊天</span>
        </div>
      </div>

      <div v-else class="notice-flow">
        <form class="notice-filters" @submit.prevent="filterNotices()">
          <h1>{{ categories[category].label }}</h1>
          <el-input
            v-model="search" maxlength="100" placeholder="搜索通知" aria-label="搜索通知"
            clearable @clear="filterNotices(category, unread, '')"
          >
            <template #prefix>
              <button type="submit" class="notice-search" aria-label="搜索通知"><Search :size="15" /></button>
            </template>
          </el-input>
          <el-switch
            :model-value="unread" size="small" active-text="只看未读" aria-label="只看未读"
            @change="filterNotices(category, !unread)"
          />
          <button
            type="button" class="list-action" aria-label="全部标为已读"
            :title="readAllDisabledReason || '全部标为已读'"
            :disabled="busy || !!readAllDisabledReason" @click="readNotices"
          >
            <CheckCheck :size="20" aria-hidden="true" />
          </button>
        </form>

        <div ref="noticeScroll" class="notice-flow__scroll">
          <LoadState
            :loading="noticeFeed.loading.value && !noticeFeed.data.value"
            :error="noticeFeed.error.value"
            :empty="!channelNotices.length"
            :empty-text="emptyNoticeText"
            @retry="reloadChannel"
          >
            <NotificationItem
              v-for="notice in channelNotices" :key="notice.id" :notice="notice"
              :busy="busy" :has-target="!!destination(notice)"
              @open="readNotice(notice, $event)" @follow="follow(notice)" @remove="removeNotice"
            />
          </LoadState>
        </div>

        <PagePagination v-model="channelPage" :total="noticeFeed.data.value?.total" :size="noticeFeed.data.value?.size" />
      </div>
    </div>

    <BlockListDrawer v-model="blockDrawer" @changed="blockRevision++" />
  </section>
</template>

<style scoped>
.messages-page, .thread-stage {
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.messages-page { height: 100%; }
.messages-banner { flex: none; }
.messages-layout {
  display: grid;
  flex: 1;
  min-height: 0;
  grid-template-columns: auto minmax(0, 1fr);
  grid-template-rows: minmax(0, 1fr);
  --chat-background: #f0f1f6;
  --chat-divider: #dfe2eb;
}
.channel-nav, .channel-nav__item, .list-action, .channel-nav__count {
  display: flex;
  align-items: center;
}
.channel-nav {
  flex: none;
  flex-direction: column;
  width: 68px;
  gap: 8px;
  padding: 12px 7px;
  background: #f7f7fb;
  border-right: 1px solid #e4e6ef;
}
.channel-nav__item, .category, .list-action {
  background: transparent;
  color: var(--color-text-muted);
  border: 0;
  padding: 0;
}
.channel-nav__item {
  position: relative;
  flex-direction: column;
  justify-content: center;
  gap: 4px;
  width: 52px;
  height: 60px;
  border-radius: 8px;
  font-size: var(--font-size-xs);
  line-height: 16px;
  font-weight: 500;
}
.channel-nav__item:hover { color: var(--color-brand); background: var(--color-surface-hover); }
.channel-nav__item[aria-pressed="true"] { color: var(--color-brand); font-weight: 600; background: #eee5f4; }
.channel-nav__count {
  position: absolute;
  top: 3px;
  right: 3px;
  justify-content: center;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  font-size: .625rem;
  font-weight: 600;
  color: var(--color-text-on-primary);
  background: var(--color-brand);
  border-radius: var(--radius-badge);
  box-shadow: 0 0 0 1.5px #f4f4fb;
}
.list-action { flex: none; justify-content: center; width: 32px; height: 32px; border-radius: var(--radius-control); }
.list-action:disabled { opacity: .45; }
.list-action:enabled:hover { color: var(--color-brand); }
.list-action:enabled:hover, .category:hover, .conversation-link:hover { background: var(--color-surface-hover); }
.thread-sidebar__top { display: flex; align-items: center; gap: 7px; padding: 13px 10px 12px 14px; }
.thread-sidebar__top .el-input { flex: 1; min-width: 0; }
.thread-sidebar__top :deep(.el-dropdown) { flex: none; }
.thread-sidebar__top :deep(.el-input__wrapper:not(.is-focus)) { box-shadow: none; background: #f1f2f7; }
.thread-sidebar__top :deep(.el-input__wrapper) { min-height: 35px; }
.thread-sidebar__scroll { flex: 1; min-height: 0; overflow-y: auto; scrollbar-width: thin; }
.thread-stage { background: var(--chat-background); }
.stage-idle {
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 14px;
  color: var(--color-text-muted);
}
.stage-idle svg { color: var(--color-brand-light-5); }
.conversation-list { padding: 0 4px; }
.conversation-link {
  display: flex;
  align-items: center;
  gap: 13px;
  width: 100%;
  padding: 13px;
  border-radius: 5px;
  border: 0;
  background: transparent;
  text-align: left;
  transition: background-color var(--transition-fast);
}
.conversation-link--selected, .conversation-link--selected:hover { background: var(--color-brand-soft); }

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
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--font-size-base);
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
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  flex-shrink: 0;
}

.conversation-preview {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: .8125rem;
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

.notice-categories { display: grid; gap: 4px; padding: 14px 10px 0; overflow-y: auto; }
.category {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 14px;
  font-size: var(--font-size-base);
  border-radius: 5px;
  color: var(--color-text-secondary);
}
.category-short { display: none; }
.category.is-active { color: var(--color-brand); font-weight: 600; background: var(--color-brand-soft); }
.category-count { margin-left: auto; color: var(--color-brand); font-size: .78rem; font-weight: 600; }
.notice-flow { display: flex; flex-direction: column; min-height: 0; min-width: 0; }
.notice-filters {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 18px 28px;
  border-bottom: 1px solid var(--color-divider);
}
.notice-filters h1 { margin: 0 auto 0 0; font-size: 1.13rem; font-weight: 650; white-space: nowrap; }
.notice-filters .el-input { max-width: 216px; min-width: 0; flex: 1; font-size: .82rem; }
.notice-filters :deep(.el-input__wrapper) { border-radius: 8px; background: #f4f5f9; }
.notice-filters :deep(.el-input__wrapper:not(.is-focus)) { box-shadow: none; }
.notice-filters :deep(.el-switch__label *) { font-size: .82rem; }
.notice-search { display: grid; place-items: center; background: none; border: 0; padding: 0; color: var(--color-text-muted); }
.notice-search:hover { color: var(--color-brand); }
.notice-flow__scroll { flex: 1; min-height: 0; overflow-y: auto; padding-inline: 28px; scrollbar-width: thin; }

@media (max-width: 1023px) {
  .channel-nav {
    flex-direction: row;
    height: 48px;
    width: auto;
    gap: 12px;
    padding: 0 12px;
    background: transparent;
    border: 0;
  }
  .channel-nav__icon { display: none; }
  .channel-nav__item { flex-direction: row; width: auto; height: 100%; font-size: 1rem; }
  .channel-nav__item[aria-pressed="true"] { background: transparent; font-weight: 700; }
  .channel-nav__item[aria-pressed="true"]::after {
    content: '';
    position: absolute;
    inset: auto 1px 5px;
    height: 3px;
    border-radius: 2px;
    background: currentColor;
  }
  .channel-nav__count { position: static; height: 17px; min-width: 17px; font-size: .7rem; box-shadow: none; }
}
@media (max-width: 780px) {
  .messages-layout { grid-template-columns: minmax(0, 1fr); }
  .messages-layout.has-notices { grid-template-rows: auto minmax(0, 1fr); }
  .has-thread .thread-sidebar, .messages-layout:not(.has-thread) .thread-stage { display: none; }
  .channel-nav { gap: 20px; padding-inline: 16px; }
  .notice-categories { grid-template-columns: repeat(4, 1fr); padding: 8px 12px; }
  .category { justify-content: center; padding: 6px 2px; gap: 4px; }
  .category svg, .category-label { display: none; }
  .category-short { display: inline; }
  .category-count { margin-left: 0; font-size: .7rem; }
  .notice-filters { padding: 12px 15px; gap: 12px; }
  .notice-filters h1 { display: none; }
  .notice-filters .el-input { max-width: none; }
  .notice-flow__scroll { padding-inline: 16px; }
}
</style>
