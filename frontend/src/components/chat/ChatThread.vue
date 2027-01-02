<script setup lang="ts">
import { useUserBlock } from '@/composables/userRelations'
import { referenceKinds } from '@/composables/references'
import StatusBanner from '@/components/shared/StatusBanner.vue'
import { useBrowsing } from '@/stores/browsing'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, CheckCheck, Flag, Images, MoreHorizontal, ShieldBan, UserRound } from '@lucide/vue'
import { markConversationRead } from '@/api/chat'
import type { Schema } from '@/api/types'
import LoadState from '@/components/shared/LoadState.vue'
import { chatTimeDivider } from '@/composables/presentation'
import { type ChatSource, useChatTitles } from '@/composables/useChatTitles'
import ReportButton from '@/components/report/ReportButton.vue'
import ChatMessage from './ChatMessage.vue'
import MessageComposer from './MessageComposer.vue'
import { useChatThread } from '@/composables/useChatThread'
import { useAction, useRequest } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'
import { useInboxStore } from '@/stores/inbox'
import { useProfileStore } from '@/stores/profile'
import ContentSkeleton from '@/components/shared/ContentSkeleton.vue'
import EmptyState from '@/components/shared/EmptyState.vue'

const props = defineProps<{ conversationId: number }>()
const emit = defineEmits<{ changed: [] }>()
const session = useSessionStore()
const inbox = useInboxStore()
const account = useProfileStore()
const route = useRoute()
const router = useRouter()
const browsing = useBrowsing()
const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof markConversationRead>>>()
const { busy, run } = useAction()
const id = props.conversationId
const {
  messages, historyLoading, hasOlder, historyError, syncError, peerReadId, peerOnline, typingLabel,
  merge, history, catchUp, inspectPresence, indicateTyping
} = useChatThread(id)
const { blocked, refreshBlock, toggleBlock: changeBlock } = useUserBlock(() => data.value?.peerUserId, run)
const threadPanel = ref<HTMLElement>()
const chatLog = ref<HTMLElement>()
const composer = ref<InstanceType<typeof MessageComposer>>()
const draggingFiles = ref(false)

function dragOver(event: DragEvent) {
  if (!event.dataTransfer?.types.includes('Files')) return
  event.preventDefault()
  draggingFiles.value = !blocked.value && !composer.value?.busy
  event.dataTransfer.dropEffect = draggingFiles.value ? 'copy' : 'none'
}

function dragLeave(event: DragEvent) {
  if (!(event.currentTarget as HTMLElement).contains(event.relatedTarget as Node | null)) draggingFiles.value = false
}

function drop(event: DragEvent) {
  draggingFiles.value = false
  if (!event.dataTransfer?.files.length) return
  event.preventDefault()
  if (!blocked.value) composer.value?.selectImages(event.dataTransfer.files, event)
}
const reportRef = ref<InstanceType<typeof ReportButton>>()

const source = computed<ChatSource | undefined>(() => {
  const taskId = Number(route.query.taskId)
  const postId = Number(route.query.postId)
  if (Number.isSafeInteger(taskId) && taskId > 0) return { type: 'task', taskId }
  if (Number.isSafeInteger(postId) && postId > 0) return { type: 'post', postId }
  return undefined
})

const titleFor = useChatTitles(messages, source)
const rows = computed(() => {
  const now = Date.now()
  return messages.value.map((message, index, list) => {
    const own = message.senderId === session.identity?.id
    const divider = chatTimeDivider(message.createdAt, list[index - 1]?.createdAt, now)
    const name = own ? account.profile?.nickname : data.value?.peerNickname
    const avatar = own ? account.profile?.avatarUrl : data.value?.peerAvatarUrl
    return { message, own, name, avatar, divider }
  })
})
const messageReport = ref<InstanceType<typeof ReportButton>>()
const reportedId = ref<number>()
const reportedMessage = computed(() => messages.value.find(message => message.id === reportedId.value))

async function reportMessage(messageId: number) {
  reportedId.value = messageId
  await nextTick()
  messageReport.value?.open()
}

async function clearSource() {
  const query = { ...route.query }
  delete query.taskId
  delete query.postId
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

watch(blocked, value => { if (!value) inspectPresence() })

async function markRead() {
  await run(async () => {
    data.value = await markConversationRead(id)
    await inbox.refreshMessages()
    emit('changed')
  })
}

function handleCommand(command: string) {
  if (command === 'profile' && data.value?.peerUserId && router.hasRoute('user-profile')) {
    const target = { name: 'user-profile', params: { userId: data.value.peerUserId } }
    if (!browsing.openTab(target)) void router.push(target)
  } else if (command === 'read') {
    void markRead()
  } else if (command === 'report') {
    reportRef.value?.open()
  } else if (command === 'block') {
    void changeBlock(data.value?.peerNickname)
  }
}

function sent(message: Schema<'MessageView'>) {
  stickToBottom = true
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

let stickToBottom = true
function trackScroll() {
  const panel = threadPanel.value
  if (panel) stickToBottom = panel.scrollHeight - panel.scrollTop - panel.clientHeight < 64
}

watch(threadPanel, (panel, _, cleanup) => {
  if (!panel) return
  const observer = new ResizeObserver(() => {
    if (stickToBottom) panel.scrollTop = panel.scrollHeight
  })
  observer.observe(panel)
  if (chatLog.value) observer.observe(chatLog.value)
  cleanup(() => observer.disconnect())
}, { flush: 'post' })

void reload()
</script>

<template>
  <router-link v-if="!data && !loading" class="mobile-back" :to="{ name: 'messages', query: { tab: 'private' } }">
    <ArrowLeft :size="18" />返回会话列表
  </router-link>
  <LoadState skeleton="chat" :loading="loading" :error="error" :empty="!data" @retry="reload">
    <div v-if="data" class="thread-pane" @dragenter="dragOver" @dragover="dragOver"
      @dragleave="dragLeave" @drop.capture="drop" @dragend="draggingFiles = false">
      <div v-if="draggingFiles" class="image-drop" role="status">
        <Images :size="48" :stroke-width="1.6" aria-hidden="true" />
        <strong>松开添加图片</strong>
        <span>支持 PNG、JPEG 和 WebP，每张不超过 5 MB</span>
      </div>
      <header class="thread-header">
        <router-link class="mobile-back" :to="{ name: 'messages', query: { tab: 'private' } }" aria-label="返回会话列表">
          <ArrowLeft :size="20" />
        </router-link>
        <BrowseLink v-if="data.peerUserId" class="peer-name" :to="{ name: 'user-profile', params: { userId: data.peerUserId } }">
          {{ data.peerNickname || '同学' }}
        </BrowseLink>
        <span v-if="blocked" class="cb-badge cb-badge--danger">已拉黑</span>
        <span v-else-if="typingLabel" :class="{ online: peerOnline }" class="peer-status">{{ typingLabel }}</span>
        <div class="thread-header__tools">
          <el-dropdown trigger="click" placement="bottom-end" @command="handleCommand">
            <button type="button" class="thread-more-btn" :disabled="busy" aria-label="更多会话操作" data-tip="更多操作">
              <MoreHorizontal :size="22" aria-hidden="true" />
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-if="data.peerUserId" command="profile">
                  <UserRound :size="14" class="menu-item-icon" />查看主页
                </el-dropdown-item>
                <el-dropdown-item command="read">
                  <CheckCheck :size="14" class="menu-item-icon" aria-hidden="true" />
                  标为已读
                </el-dropdown-item>
                <el-dropdown-item v-if="data.peerUserId" command="report" divided>
                  <Flag :size="14" class="menu-item-icon" aria-hidden="true" />
                  举报对方
                </el-dropdown-item>
                <el-dropdown-item v-if="data.peerUserId" command="block">
                  <ShieldBan :size="14" class="menu-item-icon" :class="{ 'is-danger': !blocked }" aria-hidden="true" />
                  <span :class="{ 'is-danger': !blocked }">{{ blocked ? '解除拉黑' : '拉黑对方' }}</span>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>

          <ReportButton ref="reportRef" v-if="data.peerUserId" target-type="USER" :target-id="data.peerUserId" :summary="data.peerNickname" hide-trigger />
        </div>
      </header>

      <StatusBanner v-if="syncError" tone="warning" :text="syncError" class="thread-alert">
        <el-button link @click="catchUp">重新获取消息</el-button>
      </StatusBanner>

      <div ref="threadPanel" class="chat-history" @scroll="trackScroll">
        <div ref="chatLog" class="chat-log">
          <div v-if="hasOlder || historyError" class="thread-older">
            <el-button link type="primary" size="small" :loading="historyLoading" @click="older">
              {{ historyError ? '重新加载更早的消息' : '加载更早的消息' }}
            </el-button>
            <span v-if="historyError" class="muted">{{ historyError }}</span>
          </div>
          <ContentSkeleton v-if="historyLoading && !messages.length" layout="chat" />
          <EmptyState v-else-if="!messages.length && !historyError" text="暂无消息，发一句打个招呼吧" />
          <template v-for="{ message, own, name, avatar, divider } in rows" :key="message.id">
            <time v-if="divider" class="chat-time" :datetime="message.createdAt">{{ divider }}</time>
            <ChatMessage
              :message="message" :title-for="titleFor"
              :own="own" :name="name" :avatar="avatar"
              :read="!!message.id && message.id <= peerReadId" @report="reportMessage"
            />
          </template>
        </div>
      </div>
      <ReportButton ref="messageReport" target-type="MESSAGE" :target-id="reportedId" hide-trigger
        :summary="reportedMessage?.content.map(part =>
          part.type === 'text' ? part.text : part.type === 'image' ? '[图片]' : '[' + referenceKinds[part.type].name + ']').join('')" />
      <footer class="thread-composer">
        <MessageComposer ref="composer"
          :conversation-id="id" :source="source" :source-title="source && titleFor(source)"
          :blocked="blocked" @sent="sent" @typing="indicateTyping" @clear-source="clearSource"
        />
      </footer>
    </div>
  </LoadState>
</template>

<style scoped>
.thread-pane { position: relative; height: 100%; display: flex; flex-direction: column; min-height: 0; }
.image-drop {
  position: absolute;
  inset: 0;
  z-index: 1;
  pointer-events: none;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  background: color-mix(in srgb, var(--color-surface) 85%, transparent);
  backdrop-filter: blur(3px);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}
.image-drop svg { color: var(--color-brand); margin-bottom: 6px; }
.image-drop strong { font-size: var(--font-size-xl); color: var(--color-text); }
.thread-header {
  flex: none;
  display: flex;
  align-items: center;
  height: 56px;
  gap: 12px;
  padding: 0 22px 0 25px;
  background: #f9f9fc;
  border-bottom: 1px solid var(--chat-divider);
}
.mobile-back, .thread-more-btn { display: inline-flex; align-items: center; justify-content: center; min-height: 36px; }
.mobile-back { display: none; gap: 6px; }
.peer-name { font-size: var(--font-size-lg); font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.peer-name:hover { color: var(--color-brand); }
.peer-status {
  display: flex;
  align-items: center;
  gap: 5px;
  flex: none;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}
.peer-status::before { content: ''; width: 6px; height: 6px; border-radius: 50%; background: #a8acba; }
.peer-status.online::before { background: var(--color-success); }
.thread-header__tools { display: flex; margin-left: auto; flex: none; }
.thread-more-btn { background: none; border: none; color: var(--color-text-secondary); width: 34px; border-radius: 8px; }
.thread-more-btn:enabled:is(:hover, :focus-visible, [aria-expanded="true"]) { background: var(--color-brand-soft); color: var(--color-brand); }
.menu-item-icon { margin-right: 7px; color: var(--color-text-muted); }
.is-danger { color: var(--color-danger-text); }
.thread-alert { border-radius: 0; border-inline: none; flex: none; }
.chat-history { flex: 1; min-height: 0; overflow-y: auto; overflow-anchor: none; overscroll-behavior: contain; scrollbar-width: thin; }
.chat-log { display: flex; flex-direction: column; gap: 14px; padding: 17px 26px 18px; }
.chat-time {
  align-self: center;
  padding-block: 2px;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
  line-height: 1.5;
}
.thread-older {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
}
.thread-composer { position: relative; z-index: 2; background: var(--color-surface); border-top: 1px solid var(--chat-divider); }
@media (max-width: 780px) {
  .mobile-back { display: inline-flex; }
  .thread-header { padding: 0 14px; height: 54px; gap: 8px; }
  .chat-log { padding: 16px 12px; gap: 20px; }
}
</style>
