<script setup lang="ts">
import { Ellipsis, LoaderCircle, Pencil, Settings, SquarePen, Trash2 } from '@lucide/vue'
import { ElMessageBox } from 'element-plus'
import type { AgentSchema } from '@/api/agent'
import { useAgentStore } from '@/stores/agent'
import { useAgentDrafts } from '@/stores/agentDrafts'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import { useAction } from '@/composables/useRequest'

const emit = defineEmits<{ select: []; settings: [] }>()
const store = useAgentStore()
const drafts = useAgentDrafts()
const { busy, run } = useAction()

async function rename(item: AgentSchema<'ThreadView'>) {
  const result = await ElMessageBox.prompt('对话标题', '重命名对话', {
    inputValue: item.title ?? '', confirmButtonText: '保存', cancelButtonText: '取消',
    inputValidator: value => {
      const title = value?.trim()
      if (!title) return '请输入对话标题'
      return Array.from(title).length <= 120 || '标题最多 120 个字符'
    }
  }).catch(() => null)
  if (result && result.value.trim() !== item.title) {
    await run(() => store.rename(item.threadId, result.value.trim()))
  }
}

async function remove(id: string) {
  const confirmed = await ElMessageBox.confirm('删除后，这段对话将从历史列表中移除，无法恢复。', '删除对话？', {
    confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning'
  }).catch(() => false)
  if (confirmed && await run(() => store.archive(id), '对话已删除')) emit('select')
}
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
          <span>{{ item.title || '新对话' }}</span>
        </router-link>
        <el-dropdown trigger="click" placement="bottom-end">
          <button type="button" aria-label="对话操作" title="对话操作" :disabled="busy">
            <LoaderCircle v-if="store.isRunning(item.threadId)" class="running" :size="16" aria-label="执行中" />
            <Ellipsis :size="16" />
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item :icon="Pencil" @click="rename(item)">重命名</el-dropdown-item>
              <el-dropdown-item :icon="Trash2" divided @click="remove(item.threadId)"><span class="is-danger">删除</span></el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
      <InfiniteFeedFooter v-if="store.hasMore && store.threads.length" :count="store.threads.length" :has-more="store.hasMore"
        :loading="false" :loading-more="store.loading" :error="store.error" item-label="段对话" @load-more="store.directory(true)" />
      <p v-else-if="store.error">{{ store.error }} <el-button link type="primary" @click="store.directory()">重试</el-button></p>
      <p v-else-if="store.loading">加载中…</p>
      <p v-else-if="!store.threads.length">发送第一条消息后，对话会显示在这里。</p>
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
.is-danger { color: var(--color-danger-text); }
.settings { border-top: 1px solid var(--color-divider); color: var(--color-text-secondary); }
</style>
