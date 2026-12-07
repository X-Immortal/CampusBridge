<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { blockUser, checkBlock, markConversationRead, unblockUser } from '@/api/chat'
import type { Schema } from '@/api/types'
import LoadState from '@/components/shared/LoadState.vue'
import ChatMessage from './ChatMessage.vue'
import MessageComposer from './MessageComposer.vue'
import { useChatThread } from '@/composables/useChatThread'
import { useAction, useRequest } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'
import { useInboxStore } from '@/stores/inbox'

const props = defineProps<{ conversationId: number; blockRevision: number }>()
const emit = defineEmits<{ changed: [] }>()
const session = useSessionStore()
const inbox = useInboxStore()
const route = useRoute()
const router = useRouter()
const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof markConversationRead>>>()
const { busy, run } = useAction()
const id = props.conversationId
const {
  messages, historyLoading, hasOlder, historyError, syncError, peerReadId, typingLabel,
  merge, history, catchUp, inspectPresence, indicateTyping
} = useChatThread(id)
const blocked = ref(false)
const threadPanel = ref<HTMLElement>()

const context = computed<Schema<'MessageContext'> | undefined>(() => {
  const { contextType, contextId } = route.query
  const id = Number(contextId)
  if ((contextType === 'POST' || contextType === 'TASK') && Number.isSafeInteger(id) && id > 0) return { type: contextType, id }
  return undefined
})

async function clearContext() {
  const query = { ...route.query }
  delete query.contextType
  delete query.contextId
  await router.replace({ query })
}

async function reload() {
  await load(() => markConversationRead(id))
  if (!data.value) return
  void refreshBlock()
  await history()
  inspectPresence()
  emit('changed')
}

async function refreshBlock() {
  const peerId = data.value?.peerUserId
  if (!peerId) return
  try { blocked.value = Boolean((await checkBlock(peerId)).blocked) } catch { /* Sending stays subject to server-side block checks. */ }
}

watch(() => props.blockRevision, refreshBlock)

async function markRead() {
  await run(async () => {
    data.value = await markConversationRead(id)
    await inbox.refreshMessages()
    emit('changed')
  })
}

async function toggleBlock() {
  const peerId = data.value?.peerUserId
  if (!peerId) return
  if (!blocked.value) {
    const confirmed = await ElMessageBox.confirm('拉黑后，双方将无法发送新消息。', '拉黑用户', {
      confirmButtonText: '拉黑', cancelButtonText: '取消', type: 'warning'
    }).then(() => true, () => false)
    if (!confirmed) return
  }
  await run(async () => {
    if (blocked.value) {
      await unblockUser(peerId)
      blocked.value = false
      inspectPresence()
    } else {
      const result = await blockUser(peerId)
      blocked.value = Boolean(result.blocked)
    }
  })
}

function sent(message: Schema<'MessageView'>) {
  merge([message])
  void catchUp()
  emit('changed')
}

async function older() {
  const panel = threadPanel.value
  const height = panel?.scrollHeight ?? 0
  await history()
  await nextTick()
  if (panel) panel.scrollTop += panel.scrollHeight - height
}

watch(() => messages.value.at(-1)?.id, async () => {
  const panel = threadPanel.value
  const nearBottom = !panel || panel.scrollHeight - panel.scrollTop - panel.clientHeight < 96
  await nextTick()
  if (threadPanel.value && nearBottom) threadPanel.value.scrollTop = threadPanel.value.scrollHeight
})

void reload()
</script>

<template>
  <LoadState :loading="loading" :error="error" :empty="!data" @retry="reload">
    <el-card v-if="data" shadow="never">
      <div class="stack">
        <div class="actions">
          <router-link v-if="data.peerUserId && router.hasRoute('user-profile')" :to="{ name: 'user-profile', params: { userId: data.peerUserId } }"><strong>{{ data.peerNickname || '同学' }}</strong></router-link>
          <strong v-else>{{ data.peerNickname || '同学' }}</strong>
          <span v-if="!blocked && typingLabel" class="muted">{{ typingLabel }}</span>
          <el-button link :loading="busy" @click="markRead">标为已读</el-button>
          <el-button link :loading="busy" @click="toggleBlock">{{ blocked ? '解除拉黑' : '拉黑' }}</el-button>
        </div>
        <el-alert v-if="syncError" type="warning" :title="syncError" :closable="false">
          <el-button link @click="catchUp">重试同步</el-button>
        </el-alert>
        <div ref="threadPanel" class="chat-history stack">
          <div v-if="hasOlder || historyError" class="actions">
            <el-button link type="primary" :loading="historyLoading" @click="older">{{ historyError ? '重试加载' : '加载更早的消息' }}</el-button>
            <span v-if="historyError" class="muted">{{ historyError }}</span>
          </div>
          <el-skeleton v-if="historyLoading && !messages.length" :rows="2" animated />
          <el-empty v-else-if="!messages.length && !historyError" description="暂无消息" />
          <ChatMessage
            v-for="message in messages"
            :key="message.id"
            :message="message"
            :peer="data.peerNickname"
            :own="message.senderId === session.identity?.id"
            :read="!!message.id && message.id <= peerReadId"
          />
        </div>
        <MessageComposer :conversation-id="id" :context="context" :blocked="blocked" @sent="sent" @typing="indicateTyping" @clear-context="clearContext" />
      </div>
    </el-card>
  </LoadState>
</template>

<style scoped>
.chat-history {
  align-content: start;
  max-height: min(58vh, 620px);
  min-height: 240px;
  overflow: auto;
  padding: 14px;
  background-color: var(--color-bg);
  background-image:
    linear-gradient(to right, var(--color-grid-line) 1px, transparent 1px),
    linear-gradient(to bottom, var(--color-grid-line) 1px, transparent 1px);
  background-size: 20px 20px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
}
</style>
