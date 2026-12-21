<script setup lang="ts">
import StatusBanner from '@/components/shared/StatusBanner.vue'
import { computed, ref, watch } from 'vue'
import { Bell, ClipboardList, Inbox, MessageSquare } from '@lucide/vue'
import ConversationList from '@/components/chat/ConversationList.vue'
import NotificationList from '@/components/chat/NotificationList.vue'
import { useRoute, useRouter } from 'vue-router'
import { useChatConnection } from '@/stores/chat-connection'
import { useInboxStore } from '@/stores/inbox'
import { useSessionStore } from '@/stores/session'
import BlockListDrawer from '@/components/chat/BlockListDrawer.vue'
import ChatThread from '@/components/chat/ChatThread.vue'
import MessageSidebar from '@/components/chat/MessageSidebar.vue'
import EmptyState from '@/components/shared/EmptyState.vue'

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

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const inbox = useInboxStore()
const socket = useChatConnection()

const conversationId = computed(() => Number(route.params.conversationId) || 0)
const channel = computed<Channel>(() => route.name === 'message-notifications' ? 'notifications' : 'messages')
const category = computed(() => {
  const kind = route.query.kind
  return kind === 'task' || kind === 'social' || kind === 'system' ? kind : 'all'
})
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q.trim() : '')
const search = ref('')
watch(keyword, value => { search.value = value }, { immediate: true })

function filterNotices(kind = category.value, q = search.value.trim()) {
  void router.replace({ name: 'message-notifications', query: {
    kind: kind === 'all' ? undefined : kind, q: q || undefined
  } })
}

const page = ref(1)
const blockDrawer = ref(false)
const blockRevision = ref(0)
const searchKeyword = ref('')

const conversationList = ref<InstanceType<typeof ConversationList>>()
function selectChannel(next: Channel) {
  if (next === channel.value) return
  void router.replace(next === 'messages' ? { name: 'messages', query: { tab: 'private' } } : { name: 'message-notifications' })
}

const unreadCounts = computed(() => ({ messages: inbox.messages, notifications: inbox.notifications }))
</script>

<template>
  <section class="messages-page">
    <StatusBanner v-if="socket.state === 'disconnected'" class="messages-banner" tone="warning" text="连接已断开，新消息可能延迟。">
      <el-button link type="primary" size="small" @click="socket.connect()">重新连接</el-button>
    </StatusBanner>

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

        <ConversationList
          v-if="channel === 'messages'" ref="conversationList"
          v-model:page="page" v-model:search-keyword="searchKeyword"
          :conversation-id="conversationId" @blocks="blockDrawer = true"
        />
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
          @changed="conversationList?.synchronize()"
        />
        <EmptyState v-else class="stage-idle" illustration="letter" text="选择会话开始聊天" />
      </div>

      <NotificationList
        v-else v-model:search="search" :category="category" :title="categories[category].label"
        :keyword="keyword" @filter="filterNotices(category, $event)"
      />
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
.channel-nav, .channel-nav__item, .channel-nav__count {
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
.channel-nav__item, .category {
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
.category:hover { background: var(--color-surface-hover); }
.thread-stage { background: var(--chat-background); }
.stage-idle {
  flex: 1;
  min-height: 0;
  overflow: auto;
  align-content: safe center;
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
}
</style>
