<script setup lang="ts">
import { computed, onMounted, ref, shallowRef, toRaw, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowUpRight, History, PanelRightOpen, SquarePen } from '@lucide/vue'
import { useAgentStore } from '@/stores/agent'
import { useAgentDrafts } from '@/stores/agentDrafts'
import { onTabChange } from '@/composables/tabChanges'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { useAction } from '@/composables/useRequest'
import { referenceKey } from '@/composables/agent/references'
import type { Message } from '@/composables/agent/thread'
import AgentHistory from '@/components/agent/AgentHistory.vue'
import AgentSettings from '@/components/agent/AgentSettings.vue'
import AgentUserMessage from '@/components/agent/AgentUserMessage.vue'
import RunActivity from '@/components/agent/RunActivity.vue'
import AgentTimeline from '@/components/agent/AgentTimeline.vue'
import AgentComposer from '@/components/agent/AgentComposer.vue'
import CanvasPanel from '@/components/agent/CanvasPanel.vue'
import ResizableColumns from '@/components/shared/ResizableColumns.vue'
import StatusBanner from '@/components/shared/StatusBanner.vue'
import boat from '@/assets/illustrations/paper-boat.svg'

const route = useRoute()
const router = useRouter()
const store = useAgentStore()
const drafts = useAgentDrafts()
const { busy: creating, run } = useAction()
const compact = useMediaQuery('(max-width: 900px)')
const overlay = useMediaQuery('(max-width: 1100px)')
const opening = shallowRef<Message>()
const history = ref(false)
const settings = ref(false)
const id = computed(() => String(route.params.threadId || ''))
const thread = computed(() => id.value ? store.conversation(id.value) : undefined)
const draft = computed(() => drafts.draft(id.value || drafts.active))
const panel = computed(() => thread.value?.canvases.panel)
const suggestions = ['今天还有哪些任务要处理？', '帮我起草一个代取快递的任务', '仙林校区有什么适合下课后接的任务？']

function send() {
  const input = draft.value
  const text = input.text.trim()
  if (!text && !input.pictures.length) return
  const message: Message = {
    content: input.pictures.length ? [...(text ? [{ type: 'text' as const, text }] : []), ...input.pictures.map(toRaw)] : text,
    references: input.references.map(toRaw)
  }
  const saved = { ...input }
  function restore() {
    // The user may already be composing the next message when the request is rejected.
    input.text = [saved.text, input.text].filter(Boolean).join('\n')
    input.pictures.unshift(...saved.pictures)
    const newer = input.references.filter(ref => !saved.references.some(item => referenceKey(item) === referenceKey(ref)))
    input.references = [...saved.references, ...newer]
  }
  void run(async () => {
    input.text = ''
    input.pictures = []
    input.references = []
    let target = thread.value
    if (!target) {
      opening.value = message
      try {
        target = await store.start()
      } catch (error) {
        opening.value = undefined
        restore()
        throw error
      }
    }
    void target.send({ type: 'message', message, restore })
    if (opening.value) {
      if (route.name === 'agent' && !id.value) await router.replace(drafts.target)
      opening.value = undefined
    }
  })
}

watch(thread, value => {
  if (route.name !== 'agent') return
  drafts.active = id.value
  history.value = false
  if (value && (!opening.value || !value.view.loaded) && !value.view.busy && !value.view.error) void value.refresh()
}, { immediate: true })

onTabChange(change => {
  const current = thread.value
  if (change.kind === 'agent' && change.threadId === id.value && current && !current.view.busy && !current.view.error) {
    void current.refresh()
  }
})

onMounted(() => {
  const draftId = Number(route.query.draft)
  const draftVersion = Number(route.query.version)
  if (Number.isSafeInteger(draftId) && draftId > 0 && Number.isSafeInteger(draftVersion) && draftVersion > 0) {
    drafts.attach({ type: 'draft', draftId, draftVersion })
    void router.replace(drafts.target)
  }
  void store.directory()
})
</script>

<template>
  <section class="agent-page">
    <ResizableColumns v-if="!compact" as="aside" name="agent" label="调整历史会话宽度" :min="188" :initial="236" :max="318">
      <AgentHistory class="sidebar" @settings="settings = true" />
    </ResizableColumns>
    <el-drawer v-else v-model="history" direction="ltr" title="校园助手" size="min(84vw, 320px)" append-to-body body-class="agent-drawer-body">
      <AgentHistory @select="history = false" @settings="settings = true" />
    </el-drawer>
    <div class="conversation">
      <header>
        <el-button v-if="compact" link aria-label="历史会话" @click="history = true"><History :size="19" /></el-button>
        <h1>{{ thread?.view.title || '新对话' }}</h1>
        <router-link v-if="compact" :to="{ name: 'agent', params: { threadId: '' } }" aria-label="新建对话"><SquarePen :size="18" /></router-link>
        <el-button v-if="thread?.canvases.editors.size && panel && !panel.expanded" link type="primary" @click="panel.expanded = true">
          <PanelRightOpen :size="17" />编辑区
        </el-button>
      </header>
      <StatusBanner v-if="thread?.view.error" tone="danger" :text="thread.view.error">
        <el-button link type="primary" :loading="thread.view.loading" @click="thread.refresh()">重新加载</el-button>
      </StatusBanner>
      <StatusBanner v-else-if="thread?.view.steerUnconfirmed" tone="warning" text="未能确认补充要求是否送达，请在执行结束后核对会话记录。">
        <el-button v-if="!thread.view.connected" link type="primary" :loading="thread.view.loading" @click="thread.refresh()">重新加载</el-button>
      </StatusBanner>
      <StatusBanner v-else-if="thread && !thread.view.connected && thread.log.state === 'running'" tone="info" text="助手正在执行，稍后可重新加载查看进度。">
        <el-button link type="primary" :loading="thread.view.loading" @click="thread.refresh()">重新加载</el-button>
      </StatusBanner>
      <AgentTimeline v-if="thread && (thread.log.items.length || thread.log.pending.length)" :key="id" :thread="thread" />
      <div v-else-if="opening && !thread" class="opening">
        <AgentUserMessage v-bind="opening" />
        <RunActivity />
      </div>
      <div v-else-if="thread && !thread.view.loaded" class="empty">{{ thread.view.loading ? '正在读取对话…' : '' }}</div>
      <div v-else class="empty">
        <img :src="boat" width="168" alt="" />
        <h2>今天想办点什么？</h2>
        <button v-for="text of suggestions" :key="text" type="button" :disabled="creating || thread?.view.busy" @click="draft.text = text">
          {{ text }}<ArrowUpRight :size="16" />
        </button>
      </div>
      <StatusBanner v-if="thread?.log.notice" tone="info" :text="thread.log.notice">
        <el-button link type="primary" @click="thread.log.notice = ''">知道了</el-button>
      </StatusBanner>
      <AgentComposer :key="draft.key" :draft="draft" :thread="thread" :creating="creating" @send="send" />
    </div>
    <template v-if="thread && panel && thread.canvases.editors.size">
      <el-drawer v-if="overlay" v-model="panel.expanded" :with-header="false" title="编辑区" size="min(96vw, 430px)" append-to-body body-class="agent-drawer-body">
        <CanvasPanel :key="id" :thread="thread" />
      </el-drawer>
      <CanvasPanel v-else-if="panel.expanded" :key="id" class="side-editor" :thread="thread" />
    </template>
    <AgentSettings v-if="settings" v-model="settings" />
  </section>
</template>

<style scoped>
.agent-page { display: flex; height: 100%; }
:global(.el-drawer__body.agent-drawer-body) { padding: 0; }
.sidebar { width: var(--pane-width); }
.side-editor { flex: 0 0 32%; border-left: 1px solid var(--color-divider); }
.conversation { display: flex; flex: 1; flex-direction: column; }
header { display: flex; flex: none; align-items: center; min-height: 56px; padding: 0 22px; gap: 16px; border-bottom: 1px solid var(--color-divider); }
header a, header .el-button { flex: none; }
header a { display: flex; color: var(--color-text-secondary); }
header :deep(.el-button svg) { margin-right: 4px; }
h1 { min-width: 0; margin: 0 auto 0 0; font-size: var(--font-size-lg); font-weight: 600; white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.opening { display: flex; gap: 32px; flex: 1; flex-direction: column; width: min(100% - 40px, 760px); margin: 0 auto; padding: 24px 0; overflow: auto; }
.empty { display: grid; flex: 1; min-height: 0; overflow: auto; align-content: safe center; justify-items: center; padding: 24px 12px; }
h2 { margin: 12px 0 20px; font-size: var(--font-size-xl); font-weight: 600; }
.empty button { display: flex; width: min(100%, 332px); align-items: center; justify-content: space-between; padding: 10px 12px; gap: 10px; text-align: left; color: var(--color-text-secondary); background: none; border: 0; border-radius: var(--radius-control); font-size: var(--font-size-sm); }
.empty button:hover { color: var(--color-brand); background: var(--color-brand-soft); }
.empty button svg { flex: none; color: var(--color-brand); }
.status-banner { width: min(100% - 32px, 760px); margin: 8px auto; }
@media (max-width: 780px) {
  header { min-height: 48px; padding: 0 14px; gap: 12px; }
  .empty img { width: 128px; }
}
@media (max-height: 630px) { .empty img { display: none; } }
</style>
