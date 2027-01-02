<script setup lang="ts">
import { Ellipsis, LoaderCircle, Settings, SquarePen } from '@lucide/vue'
import { useAgentStore } from '@/stores/agent'
import { useAgentDrafts } from '@/stores/agentDrafts'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadingIndicator from '@/components/shared/LoadingIndicator.vue'
import AgentNotice from './AgentNotice.vue'
import AgentThreadMenu from './AgentThreadMenu.vue'

const emit = defineEmits<{ select: []; settings: [] }>()
const store = useAgentStore()
const drafts = useAgentDrafts()
</script>

<template>
  <div class="history">
    <router-link class="new" :to="{ name: 'agent', params: { threadId: '' } }" @click="emit('select')">
      <SquarePen :size="17" />新建对话
    </router-link>
    <nav aria-label="历史会话">
      <h2>历史会话</h2>
      <div v-for="item in store.threads" :key="item.threadId" class="row" :class="{ selected: drafts.active === item.threadId }">
        <router-link :to="{ name: 'agent', params: { threadId: item.threadId } }" @click="emit('select')">
          <span data-tip>{{ item.title || '新对话' }}</span>
        </router-link>
        <AgentThreadMenu v-slot="{ busy }" :thread-id="item.threadId" :title="item.title" placement="bottom-end" @removed="emit('select')">
          <button type="button" aria-label="对话操作" data-tip="对话操作" :disabled="busy">
            <LoaderCircle v-if="store.isRunning(item.threadId)" class="running" :size="16" aria-label="执行中" />
            <Ellipsis :size="16" />
          </button>
        </AgentThreadMenu>
      </div>
      <LoadingIndicator v-if="store.loading && !store.threads.length" layout="titles" />
      <LoadingIndicator v-else-if="store.loading && store.hasMore" class="more" />
      <InfiniteFeedFooter v-else-if="store.hasMore && store.threads.length" :count="store.threads.length" :has-more="store.hasMore"
        :loading="false" :loading-more="store.loading" :error="store.error" item-label="段对话" @load-more="store.directory(true)" />
      <AgentNotice v-else-if="store.error" :text="store.error">
        <button type="button" @click="store.directory()">重试</button>
      </AgentNotice>
      <p v-else-if="!store.threads.length">暂无历史对话</p>
    </nav>
    <button class="settings" type="button" @click="emit('settings')"><Settings :size="17" />助手设置</button>
  </div>
</template>

<style scoped>
.history { height: 100%; display: flex; flex-direction: column; padding: 18px 12px 10px; background: var(--color-surface-subtle); }
button, a { display: flex; align-items: center; gap: 8px; padding: 9px; color: inherit; background: transparent; border: 0; border-radius: var(--radius-control); }
.new { margin-bottom: 8px; font-size: var(--font-size-sm); }
@media (hover: hover) {
  .new:hover { background: var(--color-surface-hover); }
}
h2, p { padding: 0 10px; color: var(--color-text-muted); font-size: var(--font-size-sm); }
h2 { margin: 16px 0 8px; font-weight: 500; }
.more { padding: 12px; }
nav { flex: 1; overflow: auto; overscroll-behavior: contain; }
.row { display: flex; align-items: center; margin-bottom: 2px; border-radius: var(--radius-control); }
.row a { flex: 1; min-width: 0; font-size: var(--font-size-sm); }
.row span { white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.row:hover, .settings:hover { background: var(--color-surface-hover); }
.row.selected { background: var(--side-active-bg); color: var(--side-active-color); font-weight: 600; }
.row button { color: var(--color-text-muted); }
.running { color: var(--color-brand); }
.running + svg { display: none; }
@media (hover: hover) {
  .row:is(:hover, :focus-within) .running { display: none; }
  .row:is(:hover, :focus-within) .running + svg { display: block; }
}
@media (prefers-reduced-motion: no-preference) {
  .running { animation: spin 1.1s linear infinite; }
  @keyframes spin { to { transform: rotate(1turn); } }
}
.row button:hover { color: var(--color-brand); }
@media (hover: hover) {
  .row:not(:hover, :focus-within) button:not([aria-expanded="true"], :has(.running)) { opacity: 0; }
}
.settings { border-top: 1px solid var(--color-divider); color: var(--color-text-secondary); }
</style>
