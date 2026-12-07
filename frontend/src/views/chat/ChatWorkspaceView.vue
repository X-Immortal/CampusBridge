<script setup lang="ts">
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { CheckCheck, MessageSquarePlus, ShieldBan } from '@lucide/vue'
import { listConversations, markAllConversationsRead } from '@/api/chat'
import ChatThread from '@/components/chat/ChatThread.vue'
import ConversationStarter from '@/components/chat/ConversationStarter.vue'
import BlockListDrawer from '@/components/chat/BlockListDrawer.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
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
    <div class="chat-frame">
      <aside class="chat-sidebar" aria-label="会话列表">
        <div class="chat-sidebar__top">
          <div class="chat-sidebar__title">
            <span>私聊会话</span>
            <span class="chat-conn mono">
              <span
                class="status-dot"
                :class="{
                  'status-dot--warn': socket.state === 'connecting',
                  'status-dot--muted': socket.state === 'disconnected'
                }"
                aria-hidden="true"
              />
              {{ socket.state === 'connected' ? '在线' : socket.state === 'connecting' ? '连接中' : '已断开' }}
              <el-button v-if="socket.state === 'disconnected'" link type="primary" size="small" @click="socket.connect()">重连</el-button>
            </span>
          </div>
          <div class="chat-sidebar__tools">
            <el-button type="primary" size="small" @click="create = true">
              <MessageSquarePlus :size="14" style="margin-right: 4px" aria-hidden="true" />
              新建
            </el-button>
            <el-button size="small" :disabled="!inbox.messages" :loading="busy" title="全部标为已读" @click="readAll">
              <CheckCheck :size="14" aria-hidden="true" />
            </el-button>
            <el-button size="small" title="拉黑管理" @click="blockDrawer = true">
              <ShieldBan :size="14" aria-hidden="true" />
            </el-button>
          </div>
        </div>

        <div class="chat-sidebar__scroll">
          <LoadState :loading="loading && !data" :error="error" :empty="!data?.items?.length" empty-text="暂无会话" @retry="refresh">
            <div class="conversation-list">
              <router-link
                v-for="entry in data?.items"
                :key="entry.id"
                class="conversation-link"
                :class="{ 'conversation-link--selected': entry.id === conversationId }"
                :to="{ name: 'conversation-detail', params: { conversationId: entry.id } }"
              >
                <strong class="conversation-peer">{{ entry.peerNickname || '同学' }}</strong>
                <span v-if="entry.unreadCount" class="conversation-unread mono">{{ entry.unreadCount }}</span>
                <span class="muted conversation-preview">{{ entry.lastMessagePreview || '暂无消息' }}</span>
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
          <el-empty description="从左侧选择一个会话，或点击“新建”发起私聊" :image-size="72" />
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
  grid-template-columns: 276px minmax(0, 1fr);
  height: clamp(500px, calc(100vh - 150px), 780px);
  background: var(--color-surface);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
  overflow: hidden;
}

.chat-sidebar {
  display: flex;
  flex-direction: column;
  min-height: 0;
  background: var(--color-surface-subtle);
  border-right: 1.5px solid var(--color-border-ink);
}

.chat-sidebar__top {
  display: grid;
  gap: 10px;
  padding: 12px;
  background: var(--color-shell);
  border-bottom: 1px solid var(--color-border);
}

.chat-sidebar__title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: var(--font-size-sm);
  font-weight: 700;
}

.chat-conn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-xs);
  font-weight: 500;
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
  gap: 8px;
}

.conversation-link {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 4px 8px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  padding: 10px 12px;
  transition: background-color var(--transition-fast), border-color var(--transition-fast);
}

.conversation-link:hover {
  background: var(--color-surface-hover);
  border-color: var(--color-border-ink);
}

.conversation-link--selected {
  border: 1.5px solid var(--color-success);
  background: var(--color-success-bg);
  box-shadow: var(--shadow-sm);
}

.conversation-peer {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--font-size-sm);
}

.conversation-unread {
  padding: 1px 6px;
  font-size: 0.72rem;
  font-weight: 700;
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  border-radius: var(--radius-sm);
}

.conversation-preview {
  grid-column: 1 / -1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: var(--font-size-xs);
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
  background-color: var(--color-bg);
  background-image:
    linear-gradient(to right, var(--color-grid-line) 1px, transparent 1px),
    linear-gradient(to bottom, var(--color-grid-line) 1px, transparent 1px);
  background-size: 20px 20px;
}

@media (max-width: 780px) {
  .chat-frame {
    grid-template-columns: 1fr;
    height: auto;
    min-height: 540px;
  }

  .chat-sidebar {
    max-height: 240px;
    border-right: none;
    border-bottom: 1.5px solid var(--color-border-ink);
  }
}
</style>
