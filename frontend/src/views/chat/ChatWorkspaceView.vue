<script setup lang="ts">
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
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
    <div class="actions">
      <h1 class="section-title">私聊</h1>
      <el-button type="primary" @click="create = true">新建私聊</el-button>
      <el-button @click="blockDrawer = true">拉黑管理</el-button>
      <el-button :disabled="!inbox.messages" :loading="busy" @click="readAll">全部标为已读</el-button>
      <el-tag v-if="socket.state !== 'connected'" type="info">{{ socket.state === 'connecting' ? '实时连接中' : '实时连接已断开' }}</el-tag>
      <el-button v-if="socket.state === 'disconnected'" link @click="socket.connect()">重连</el-button>
    </div>
    <div class="chat-columns">
      <section class="stack" aria-label="会话列表">
        <LoadState :loading="loading && !data" :error="error" :empty="!data?.items?.length" empty-text="暂无会话" @retry="refresh">
          <router-link
            v-for="entry in data?.items"
            :key="entry.id"
            class="conversation-link"
            :class="{ 'conversation-link--selected': entry.id === conversationId }"
            :to="{ name: 'conversation-detail', params: { conversationId: entry.id } }"
          >
            <strong>{{ entry.peerNickname || '同学' }}</strong>
            <el-tag v-if="entry.unreadCount" type="warning" size="small">{{ entry.unreadCount }} 未读</el-tag>
            <span class="muted conversation-preview">{{ entry.lastMessagePreview || '暂无消息' }}</span>
          </router-link>
          <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
        </LoadState>
      </section>
      <ChatThread
        v-if="conversationId"
        :key="`${session.sessionVersion}:${conversationId}`"
        :conversation-id="conversationId"
        :block-revision="blockRevision"
        @changed="synchronize"
      />
      <el-empty v-else description="选择会话查看消息" />
    </div>
    <ConversationStarter v-model="create" />
    <BlockListDrawer v-model="blockDrawer" @changed="blockRevision++" />
  </section>
</template>

<style scoped>
.chat-columns {
  display: grid;
  grid-template-columns: minmax(220px, 0.8fr) minmax(0, 2fr);
  align-items: start;
  gap: 16px;
}
.conversation-link {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 6px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  padding: 10px 14px;
}
.conversation-link--selected { border-color: var(--color-brand); background: var(--color-brand-soft); }
.conversation-preview { grid-column: 1 / -1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
@media (max-width: 700px) { .chat-columns { grid-template-columns: 1fr; } }
</style>
