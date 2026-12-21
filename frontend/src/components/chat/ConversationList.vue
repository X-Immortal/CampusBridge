<script setup lang="ts">
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { BadgeCheck, CheckCheck, MapPin, MoreHorizontal, MessageSquarePlus, Search, ShieldBan } from '@lucide/vue'
import { searchUsers } from '@/api/account'
import { createConversation, listConversations, markAllConversationsRead } from '@/api/chat'
import type { Schema } from '@/api/types'
import { formatRelativeTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import { useChatConnection } from '@/stores/chat-connection'
import { useInboxStore } from '@/stores/inbox'
import { useSessionStore } from '@/stores/session'
import LoadState from '@/components/shared/LoadState.vue'
import ChatAvatar from '@/components/chat/ChatAvatar.vue'

defineProps<{ conversationId: number }>()
const emit = defineEmits<{ blocks: [] }>()
const page = defineModel<number>('page', { required: true })
const searchKeyword = defineModel<string>('searchKeyword', { required: true })
const router = useRouter()
const session = useSessionStore()
const inbox = useInboxStore()
const socket = useChatConnection()

const conversations = useRequest<Awaited<ReturnType<typeof listConversations>>>()
const userSearch = useRequest<Schema<'PagedResultUserSearchView'>>()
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

defineExpose({ synchronize })

const searchPending = ref(false)
function runUserSearch() {
  clearTimeout(searchTimer)
  searchPending.value = false
  const keyword = trimmedSearch.value
  if (keyword) void userSearch.load(() => searchUsers({ keyword, page: 1, size: 20 }))
}

watch(trimmedSearch, keyword => {
  clearTimeout(searchTimer)
  userSearch.reset()
  searchPending.value = !!keyword
  if (keyword) searchTimer = setTimeout(runUserSearch, 220)
}, { immediate: true })

watch([page, () => session.sessionVersion], refreshConversations, { immediate: true })
watch(() => socket.synchronization, synchronize)
watch(() => socket.latest, frame => {
  if (frame?.type === 'MESSAGE') synchronize()
})
onScopeDispose(() => {
  clearTimeout(refreshTimer)
  clearTimeout(searchTimer)
})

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
</script>

<template>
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
          <el-dropdown-item @click="emit('blocks')"><ShieldBan :size="15" />黑名单</el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>
  </div>

  <div class="thread-sidebar__scroll" aria-label="会话列表">
    <template v-if="isSearching">
      <LoadState skeleton="people"
        :loading="searchPending || userSearch.loading.value"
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
      <LoadState skeleton="people"
        :loading="conversations.loading.value && !conversations.data.value"
        :error="conversations.error.value"
        :empty="!conversations.data.value?.items?.length"
        empty-text="还没有私信" illustration="letter"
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

<style scoped>
.list-action {
  display: flex;
  align-items: center;
  background: transparent;
  color: var(--color-text-muted);
  border: 0;
  padding: 0;
  flex: none;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: var(--radius-control);
}
.list-action:enabled:hover { color: var(--color-brand); }
.list-action:enabled:hover, .conversation-link:hover { background: var(--color-surface-hover); }
.thread-sidebar__top { display: flex; align-items: center; gap: 7px; padding: 13px 10px 12px 14px; }
.thread-sidebar__top .el-input { flex: 1; min-width: 0; }
.thread-sidebar__top :deep(.el-dropdown) { flex: none; }
.thread-sidebar__top :deep(.el-input__wrapper:not(.is-focus)) { box-shadow: none; background: #f1f2f7; }
.thread-sidebar__top :deep(.el-input__wrapper) { min-height: 35px; }
.thread-sidebar__scroll { flex: 1; min-height: 0; overflow-y: auto; scrollbar-width: thin; }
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

@media (min-width: 781px) {
  .thread-sidebar__scroll :deep(.load-empty img) { display: none; }
}
@media (max-width: 780px) {
  .thread-sidebar__scroll:has(> .load-empty) { display: grid; align-items: center; padding-bottom: 10%; }
}
</style>
