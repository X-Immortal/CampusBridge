<script setup lang="ts">
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { CheckCheck, MessageSquarePlus, ShieldBan } from '@lucide/vue'
import { listConversations, markAllConversationsRead } from '@/api/chat'
import { formatRelativeTime } from '@/composables/presentation'
import ChatThread from '@/components/chat/ChatThread.vue'
import ConversationStarter from '@/components/chat/ConversationStarter.vue'
import BlockListDrawer from '@/components/chat/BlockListDrawer.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import { useAction, useRequest } from '@/composables/useRequest'
import { useChatConnection } from '@/stores/chat-connection'
import { useInboxStore } from '@/stores/inbox'
import { useSessionStore } from '@/stores/session'

const route = useRoute()
const conversationId = computed(() => Number(route.params.conversationId) || 0)
const session = useSessionStore()
const inbox = useInboxStore()
const socket = useChatConnection()
const page = ref(1)
const create = ref(false)
const blockDrawer = ref(false)
const blockRevision = ref(0)
const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof listConversations>>>()
const { busy, run } = useAction()
let refreshTimer: ReturnType<typeof setTimeout> | undefined
const refresh = () => load(() => listConversations({ page: page.value }))

function synchronize() {
  clearTimeout(refreshTimer)
  refreshTimer = setTimeout(() => void refresh(), 100)
}

watch([page, () => session.sessionVersion], refresh, { immediate: true })
watch(() => socket.synchronization, synchronize)
watch(() => socket.latest, frame => {
  if (frame?.type === 'MESSAGE') synchronize()
})
onScopeDispose(() => clearTimeout(refreshTimer))

async function readAll() {
  await run(async () => {
    await markAllConversationsRead()
    await Promise.all([refresh(), inbox.refreshMessages()])
  }, '全部会话已标为已读')
}
</script>

<template>
  <section class="chat-workspace">
    <div class="chat-frame" :class="{ 'chat-frame--has-active': conversationId > 0 }">
      <aside class="chat-sidebar" aria-label="会话列表">
        <div class="chat-sidebar__top">
          <div class="chat-sidebar__title">
            <span class="chat-sidebar__heading">站内私聊</span>
            <span class="chat-conn">
              <span
                class="status-dot"
                :class="{
                  'status-dot--warn': socket.state === 'connecting',
                  'status-dot--muted': socket.state === 'disconnected'
                }"
                aria-hidden="true"
              />
              {{ socket.state === 'connected' ? '实时在线' : socket.state === 'connecting' ? '连接中' : '已断开' }}
              <el-button v-if="socket.state === 'disconnected'" link type="primary" size="small" @click="socket.connect()">重连</el-button>
            </span>
          </div>
          <div class="chat-sidebar__tools">
            <el-button type="primary" size="small" @click="create = true">
              <MessageSquarePlus :size="14" style="margin-right: 4px" aria-hidden="true" />
              新建私聊
            </el-button>
            <el-button size="small" :disabled="!inbox.messages" :loading="busy" title="全部标为已读" @click="readAll">
              <CheckCheck :size="14" aria-hidden="true" />
            </el-button>
            <el-button size="small" title="拉黑名单" @click="blockDrawer = true">
              <ShieldBan :size="14" aria-hidden="true" />
            </el-button>
          </div>
        </div>

        <div class="chat-sidebar__scroll">
          <LoadState :loading="loading && !data" :error="error" :empty="!data?.items?.length" empty-text="还没有私聊会话" @retry="refresh">
            <div class="conversation-list">
              <router-link
                v-for="entry in data?.items"
                :key="entry.id"
                class="conversation-link"
                :class="{ 'conversation-link--selected': entry.id === conversationId }"
                :to="{ name: 'conversation-detail', params: { conversationId: entry.id } }"
              >
                <UserAvatar :name="entry.peerNickname" size="sm" />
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
          <el-empty description="从左侧选择一个会话，或点击“新建私聊”联系同学" :image-size="76" />
        </div>
      </div>
    </div>

    <ConversationStarter v-model="create" />
    <BlockListDrawer v-model="blockDrawer" @changed="blockRevision++" />
  </section>
</template>

<style scoped>
.chat-frame {
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  height: clamp(540px, calc(100vh - 156px), 800px);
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
  background: var(--color-surface-subtle);
  border-right: 1px solid var(--color-border);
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
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
}

.chat-conn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.chat-sidebar__tools {
  display: flex;
  align-items: center;
  gap: 6px;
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
  padding: 10px 12px;
  border-radius: var(--radius-control);
  border: 1px solid transparent;
  transition: background-color var(--transition-fast), border-color var(--transition-fast);
}

.conversation-link:hover {
  background: var(--color-surface-subtle);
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
  color: #fff;
  border-radius: var(--radius-pill);
  flex-shrink: 0;
}

:root[data-style='retro'] .conversation-unread {
  border-radius: var(--radius-sm);
}

.chat-stage {
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.chat-empty {
  flex: 1;
  display: grid;
  place-items: center;
  background: var(--color-bg);
}

@media (max-width: 780px) {
  .chat-frame {
    grid-template-columns: 1fr;
    height: calc(100vh - 130px);
    min-height: 480px;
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
