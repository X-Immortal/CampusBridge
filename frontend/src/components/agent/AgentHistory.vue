<script setup lang="ts">
import { Archive, Settings, SquarePen } from '@lucide/vue'
import { ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'
import { useAgentStore } from '@/stores/agent'
import { useAgentDrafts } from '@/stores/agentDrafts'
import { useAction } from '@/composables/useRequest'

const emit = defineEmits<{ select: []; settings: [] }>()
const store = useAgentStore()
const drafts = useAgentDrafts()
const router = useRouter()
const { busy, run } = useAction()

async function archive(id: string) {
  const confirmed = await ElMessageBox.confirm('归档后，这段对话将从历史列表移除。', '归档对话？', {
    confirmButtonText: '归档', cancelButtonText: '取消'
  }).catch(() => false)
  if (!confirmed) return
  await run(async () => {
    await store.archive(id)
    if (router.currentRoute.value.params.threadId === id) await router.replace({ name: 'agent', params: { threadId: '' } })
  }, '对话已归档')
}
</script>

<template>
  <div class="history">
    <router-link class="new" :to="{ name: 'agent', params: { threadId: '' } }" @click="emit('select')">
      <SquarePen :size="17" />新建对话
    </router-link>
    <h2>历史会话</h2>
    <nav aria-label="历史会话">
      <div v-for="item in store.threads" :key="item.threadId" class="row" :class="{ selected: drafts.active === item.threadId }">
        <router-link :to="{ name: 'agent', params: { threadId: item.threadId } }" @click="emit('select')">
          <span>{{ item.title || item.lastMessagePreview || '新对话' }}</span>
        </router-link>
        <button type="button" aria-label="归档对话" title="归档对话" :disabled="busy" @click="archive(item.threadId)">
          <Archive :size="15" />
        </button>
      </div>
      <p v-if="store.error">{{ store.error }} <el-button link type="primary" @click="store.directory()">重试</el-button></p>
      <p v-else-if="store.loading">加载中…</p>
      <p v-else-if="!store.threads.length">发送第一条消息后，对话会显示在这里。</p>
      <el-button v-else-if="store.hasMore" link type="primary" @click="store.directory(true)">更多对话</el-button>
    </nav>
    <button class="settings" type="button" @click="emit('settings')"><Settings :size="17" />助手设置</button>
  </div>
</template>

<style scoped>
.history { height: 100%; display: flex; flex-direction: column; padding: 18px 12px 10px; background: var(--color-surface-subtle); }
button, a { display: flex; align-items: center; gap: 8px; padding: 9px; color: inherit; background: transparent; border: 0; border-radius: var(--radius-control); }
.new { justify-content: center; font-weight: 600; background: var(--color-surface); color: var(--color-brand); border: 1px solid var(--color-brand-border); }
.new:hover { background: var(--color-brand-soft); }
h2, p { padding: 0 10px; color: var(--color-text-muted); font-size: var(--font-size-sm); }
h2 { margin: 24px 0 8px; font-weight: 500; }
nav { flex: 1; overflow: auto; }
.row { display: flex; align-items: center; margin-bottom: 3px; border-radius: var(--radius-control); }
.row a { flex: 1; font-size: var(--font-size-sm); }
.row span { white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.row:hover, .settings:hover { background: var(--color-surface-hover); }
.row.selected { background: var(--side-active-bg); color: var(--side-active-color); font-weight: 600; }
.row button { color: var(--color-text-muted); }
.row button:hover { color: var(--color-brand); }
@media (hover: hover) {
  .row:not(:hover, :focus-within) button { opacity: 0; }
}
.settings { border-top: 1px solid var(--color-divider); color: var(--color-text-secondary); }
</style>
