<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'
import { blockUser, checkBlock, markConversationRead, unblockUser } from '@/api/chat'
import type { Schema } from '@/api/types'
import LoadState from '@/components/shared/LoadState.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import ReportButton from '@/components/report/ReportButton.vue'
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
  const parsed = Number(contextId)
  if ((contextType === 'POST' || contextType === 'TASK') && Number.isSafeInteger(parsed) && parsed > 0) return { type: contextType, id: parsed }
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
  try { blocked.value = Boolean((await checkBlock(peerId)).blocked) } catch { /* Server-side block checks still apply. */ }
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
      confirmButtonText: '确认拉黑', cancelButtonText: '取消', type: 'warning'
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
    <div v-if="data" class="thread-pane">
      <header class="thread-header">
        <div class="thread-header__peer">
          <router-link class="mobile-back" :to="{ name: 'conversations' }" aria-label="返回会话列表">
            <ArrowLeft :size="17" aria-hidden="true" />
          </router-link>
          <UserAvatar :src="data.peerAvatarUrl" :name="data.peerNickname" size="sm" />
          <div class="thread-header__meta">
            <router-link
              v-if="data.peerUserId && router.hasRoute('user-profile')"
              class="link-title"
              :to="{ name: 'user-profile', params: { userId: data.peerUserId } }"
            >
              {{ data.peerNickname || '同学' }}
            </router-link>
            <strong v-else>{{ data.peerNickname || '同学' }}</strong>
            <span v-if="!blocked && typingLabel" class="thread-header__status">{{ typingLabel }}</span>
          </div>
        </div>
        <div class="actions">
          <el-button link size="small" :loading="busy" @click="markRead">标为已读</el-button>
          <ReportButton v-if="data.peerUserId" target-type="USER" :target-id="data.peerUserId" />
          <el-button link size="small" :type="blocked ? 'primary' : 'danger'" :loading="busy" @click="toggleBlock">
            {{ blocked ? '解除拉黑' : '拉黑' }}
          </el-button>
        </div>
      </header>

      <el-alert v-if="syncError" type="warning" :title="syncError" :closable="false" class="thread-alert">
        <el-button link @click="catchUp">重试同步</el-button>
      </el-alert>

      <div ref="threadPanel" class="chat-history">
        <div v-if="hasOlder || historyError" class="thread-older">
          <el-button link type="primary" size="small" :loading="historyLoading" @click="older">
            {{ historyError ? '重试加载历史' : '加载更早的消息' }}
          </el-button>
          <span v-if="historyError" class="muted">{{ historyError }}</span>
        </div>
        <el-skeleton v-if="historyLoading && !messages.length" :rows="2" animated />
        <el-empty v-else-if="!messages.length && !historyError" description="暂无消息，发一句打个招呼吧" :image-size="64" />
        <ChatMessage
          v-for="message in messages"
          :key="message.id"
          :message="message"
          :peer="data.peerNickname"
          :own="message.senderId === session.identity?.id"
          :read="!!message.id && message.id <= peerReadId"
        />
      </div>

      <footer class="thread-composer">
        <MessageComposer :conversation-id="id" :context="context" :blocked="blocked" @sent="sent" @typing="indicateTyping" @clear-context="clearContext" />
      </footer>
    </div>
  </LoadState>
</template>

<style scoped>
.thread-pane {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 460px;
}

.thread-header {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 12px 18px;
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-border-soft);
}

.thread-header__peer {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.mobile-back {
  display: none;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: var(--radius-sm);
  color: var(--color-text-secondary);
}

.mobile-back:hover {
  background: var(--color-surface-subtle);
}

.thread-header__meta {
  display: grid;
  line-height: 1.25;
}

.thread-header__status {
  font-size: var(--font-size-xs);
  color: var(--color-brand);
}

.thread-alert {
  border-radius: 0;
  border-inline: none;
}

.chat-history {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  overflow-y: auto;
  padding: 18px;
  background: var(--color-surface-subtle);
}

.thread-older {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 8px;
}

.thread-composer {
  padding: 12px 18px 14px;
  background: var(--color-surface);
  border-top: 1px solid var(--color-border-soft);
}

@media (max-width: 780px) {
  .mobile-back {
    display: inline-flex;
  }
}
</style>
