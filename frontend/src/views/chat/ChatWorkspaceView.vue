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
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <div class="chat-status-line mono">
          <span
            class="status-dot"
            :class="{
              'status-dot--warn': socket.state === 'connecting',
              'status-dot--muted': socket.state === 'disconnected'
            }"
            aria-hidden="true"
          />
          <span>{{ socket.state === 'connected' ? '实时连接已就绪' : socket.state === 'connecting' ? '实时连接中' : '实时连接已断开' }}</span>
          <el-button v-if="socket.state === 'disconnected'" link type="primary" @click="socket.connect()">重连</el-button>
        </div>
        <h1 class="section-title">私聊工作区</h1>
      </div>
      <div class="actions">
        <el-button type="primary" @click="create = true">
          <MessageSquarePlus :size="15" style="margin-right: 4px" aria-hidden="true" />
          新建私聊
        </el-button>
        <el-button @click="blockDrawer = true">
          <ShieldBan :size="15" style="margin-right: 4px" aria-hidden="true" />
          拉黑管理
        </el-button>
        <el-button :disabled="!inbox.messages" :loading="busy" @click="readAll">
          <CheckCheck :size="15" style="margin-right: 4px" aria-hidden="true" />
          全部标为已读
        </el-button>
      </div>
    </header>

    <div class="chat-columns">
      <aside class="chat-sidebar" aria-label="会话列表">
        <div class="chat-sidebar__head">
          <span>所有会话</span>
          <span v-if="data?.total" class="mono muted">{{ data.total }}</span>
        </div>
        <div class="chat-sidebar__list">
          <LoadState :loading="loading && !data" :error="error" :empty="!data?.items?.length" empty-text="暂无会话" @retry="refresh">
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
        <el-card v-else class="chat-empty-card">
          <el-empty description="从左侧选择一个会话开始聊天" :image-size="72" />
        </el-card>
      </div>
    </div>

    <ConversationStarter v-model="create" />
    <BlockListDrawer v-model="blockDrawer" @changed="blockRevision++" />
  </section>
</template>

<style scoped>
.chat-status-line {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.chat-columns {
  display: grid;
  grid-template-columns: minmax(240px, 280px) minmax(0, 1fr);
  align-items: start;
  gap: 18px;
}

.chat-sidebar {
  background: var(--color-surface-subtle);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
  overflow: hidden;
}

.chat-sidebar__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 11px 14px;
  font-size: var(--font-size-sm);
  font-weight: 700;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-shell);
}

.chat-sidebar__list {
  display: grid;
  gap: 8px;
  padding: 10px;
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
}

.chat-empty-card {
  min-height: 320px;
  display: grid;
  place-items: center;
}

@media (max-width: 760px) {
  .chat-columns {
    grid-template-columns: 1fr;
  }
}
</style>
