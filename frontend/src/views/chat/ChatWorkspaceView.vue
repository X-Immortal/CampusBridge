<script setup lang="ts">
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { BadgeCheck, CheckCheck, MapPin, MessageSquare, MessageSquarePlus, Search, ShieldBan } from '@lucide/vue'
import { searchUsers } from '@/api/account'
import { createConversation, listConversations, markAllConversationsRead } from '@/api/chat'
import type { Schema } from '@/api/types'
import { formatRelativeTime } from '@/composables/presentation'
import ChatThread from '@/components/chat/ChatThread.vue'
import BlockListDrawer from '@/components/chat/BlockListDrawer.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import { useAction, useRequest } from '@/composables/useRequest'
import { useChatConnection } from '@/stores/chat-connection'
import { useInboxStore } from '@/stores/inbox'
import { useSessionStore } from '@/stores/session'

const route = useRoute()
const router = useRouter()
const conversationId = computed(() => Number(route.params.conversationId) || 0)
const session = useSessionStore()
const inbox = useInboxStore()
const socket = useChatConnection()
const page = ref(1)
const blockDrawer = ref(false)
const blockRevision = ref(0)
const searchKeyword = ref('')
const searchInputRef = ref<{ focus: () => void }>()
const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof listConversations>>>()
const userSearch = useRequest<Schema<'PagedResultUserSearchView'>>()
const { busy, run } = useAction()
let refreshTimer: ReturnType<typeof setTimeout> | undefined
let searchTimer: ReturnType<typeof setTimeout> | undefined

const trimmedSearch = computed(() => searchKeyword.value.trim())
const isSearching = computed(() => trimmedSearch.value.length > 0)
const searchCandidates = computed(() =>
  (userSearch.data.value?.items ?? []).filter(user => user.userId && user.userId !== session.identity?.id)
)

const refresh = () => load(() => listConversations({ page: page.value }))

function synchronize() {
  clearTimeout(refreshTimer)
  refreshTimer = setTimeout(() => void refresh(), 100)
}

async function runUserSearch() {
  const q = trimmedSearch.value
  if (!q) {
    userSearch.data.value = undefined
    userSearch.error.value = ''
    return
  }
  await userSearch.load(() => searchUsers({ keyword: q, page: 1, size: 20 }))
}

watch([page, () => session.sessionVersion], refresh, { immediate: true })
watch(() => socket.synchronization, synchronize)
watch(() => socket.latest, frame => {
  if (frame?.type === 'MESSAGE') synchronize()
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

async function startChat(user: Schema<'UserSearchView'>) {
  if (!user.userId) return
  let createdId: number | undefined
  const ok = await run(async () => {
    const conv = await createConversation({ peerUserId: user.userId! })
    createdId = conv.id
  })
  if (ok && createdId) {
    searchKeyword.value = ''
    synchronize()
    await router.push({ name: 'conversation-detail', params: { conversationId: createdId } })
  }
}

async function readAll() {
  await run(async () => {
    await markAllConversationsRead()
    await Promise.all([refresh(), inbox.refreshMessages()])
  }, '全部会话已标为已读')
}

function focusSearch() {
  searchInputRef.value?.focus()
}
</script>

<template>
  <section class="page-detail chat-workspace">
    <div v-if="socket.state === 'disconnected'" class="status-banner status-banner--warning chat-disconnect-banner">
      <span>私聊实时连接已断开</span>
      <el-button link type="primary" size="small" @click="socket.connect()">重新连接</el-button>
    </div>

    <div class="chat-frame" :class="{ 'chat-frame--has-active': conversationId > 0 }">
      <aside class="chat-sidebar" aria-label="会话列表">
        <div class="chat-sidebar__top">
          <div class="chat-sidebar__title">
            <h1 class="chat-sidebar__heading">私聊</h1>
            <div class="chat-sidebar__icon-tools">
              <button
                type="button"
                class="quiet-control chat-icon-btn"
                :disabled="!inbox.messages || busy"
                title="全部已读"
                aria-label="全部已读"
                @click="readAll"
              >
                <CheckCheck :size="14" aria-hidden="true" />
              </button>
              <button
                type="button"
                class="quiet-control chat-icon-btn"
                title="拉黑名单"
                aria-label="拉黑名单"
                @click="blockDrawer = true"
              >
                <ShieldBan :size="14" aria-hidden="true" />
              </button>
            </div>
          </div>

          <el-input
            ref="searchInputRef"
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

        <div class="chat-sidebar__scroll">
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
                  class="conversation-link search-user-btn"
                  :disabled="busy"
                  @click="startChat(user)"
                >
                  <UserAvatar :src="user.avatarUrl" :name="user.nickname" size="sm" />
                  <div class="conversation-info">
                    <div class="conversation-row-top">
                      <span class="search-user-name">
                        <strong>{{ user.nickname || '同学' }}</strong>
                        <BadgeCheck v-if="user.verified" :size="13" class="verified-icon" aria-label="已实名" />
                      </span>
                      <MessageSquarePlus :size="14" class="search-user-action" aria-hidden="true" />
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

          <LoadState v-else :loading="loading && !data" :error="error" :empty="!data?.items?.length" empty-text="暂无私聊会话" @retry="refresh">
            <div class="conversation-list">
              <router-link
                v-for="entry in data?.items"
                :key="entry.id"
                class="conversation-link"
                :class="{ 'conversation-link--selected': entry.id === conversationId }"
                :to="{ name: 'conversation-detail', params: { conversationId: entry.id } }"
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
            <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
          </LoadState>
        </div>
      </aside>

      <div class="chat-stage">
        <ChatThread
          v-if="conversationId"
          :key="`${session.sessionVersion}:${conversationId}`"
          :conversation-id="conversationId"
          :block-revision="blockRevision"
          @changed="synchronize"
        />
        <div v-else class="chat-empty">
          <div class="chat-empty__card">
            <span class="chat-empty__icon" aria-hidden="true">
              <MessageSquare :size="22" />
            </span>
            <h2>选择左侧会话开始聊天</h2>
            <button type="button" class="paper-action paper-action--primary" @click="focusSearch">
              <Search :size="14" aria-hidden="true" />
              搜索同学发起私聊
            </button>
          </div>
        </div>
      </div>
    </div>

    <BlockListDrawer v-model="blockDrawer" @changed="blockRevision++" />
  </section>
</template>

<style scoped>
.chat-disconnect-banner {
  margin-bottom: 12px;
}

.chat-frame {
  display: grid;
  grid-template-columns: 316px minmax(0, 1fr);
  height: calc(100dvh - var(--header-offset, 60px) - 48px);
  min-height: 420px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
  overflow: hidden;
}

.chat-sidebar {
  display: flex;
  flex-direction: column;
  min-height: 0;
  background: var(--color-surface);
  border-right: 1px solid var(--color-border-soft);
}

.chat-sidebar__top {
  display: grid;
  gap: 10px;
  padding: 14px 16px;
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-border-soft);
}

.chat-sidebar__title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.chat-sidebar__heading {
  margin: 0;
  font-size: var(--font-size-lg);
  font-weight: 700;
  color: var(--color-text);
}

.chat-sidebar__icon-tools {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.chat-icon-btn {
  min-height: 28px;
  padding: 4px 8px;
}

.chat-icon-btn:disabled {
  opacity: 0.45;
}

.chat-sidebar__scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 10px;
}

.conversation-list {
  display: grid;
  gap: 4px;
}

.conversation-link {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 10px 12px;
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

.search-user-name {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  min-width: 0;
}

.verified-icon {
  color: var(--color-success-text);
  flex-shrink: 0;
}

.search-user-action {
  color: var(--color-brand);
  flex-shrink: 0;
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
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--font-size-sm);
  color: var(--color-text);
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

.chat-stage {
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: var(--color-surface-subtle);
}

.chat-empty {
  flex: 1;
  display: grid;
  place-items: center;
  padding: 24px;
}

.chat-empty__card {
  display: grid;
  justify-items: center;
  gap: 12px;
  max-width: 320px;
  text-align: center;
}

.chat-empty__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border-radius: var(--radius-card);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  color: var(--color-brand);
}

.chat-empty__card h2 {
  margin: 0;
  font-size: var(--font-size-base);
  color: var(--color-text);
}

@media (max-width: 780px) {
  .chat-frame {
    grid-template-columns: 1fr;
    height: calc(100dvh - var(--header-offset, 60px) - 28px);
    min-height: 360px;
  }

  .chat-frame--has-active .chat-sidebar {
    display: none;
  }

  .chat-frame:not(.chat-frame--has-active) .chat-stage {
    display: none;
  }

  .chat-sidebar {
    border-right: none;
  }
}
</style>
