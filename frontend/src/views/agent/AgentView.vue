<script setup lang="ts">
import { computed, onMounted, ref, shallowRef, useTemplateRef, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router'
import { ArrowUpRight, ChevronDown, History, List, PanelRightOpen, SquarePen } from '@lucide/vue'
import { useAgentStore } from '@/stores/agent'
import { takeDraft, useAgentDrafts } from '@/stores/agentDrafts'
import { onTabChange } from '@/composables/tabChanges'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { useBeforeUnload } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'
import type { Message } from '@/composables/agent/input'
import AgentThreadMenu from '@/components/agent/AgentThreadMenu.vue'
import AgentHistory from '@/components/agent/AgentHistory.vue'
import AgentSettings from '@/components/agent/AgentSettings.vue'
import AgentUserMessage from '@/components/agent/AgentUserMessage.vue'
import RunActivity from '@/components/agent/RunActivity.vue'
import AgentTimeline from '@/components/agent/AgentTimeline.vue'
import AgentComposer from '@/components/agent/AgentComposer.vue'
import CanvasDirectory from '@/components/agent/CanvasDirectory.vue'
import CanvasPanel from '@/components/agent/CanvasPanel.vue'
import ImageDropZone from '@/components/shared/ImageDropZone.vue'
import ResizableColumns from '@/components/shared/ResizableColumns.vue'
import AgentNotice from '@/components/agent/AgentNotice.vue'
import LoadingIndicator from '@/components/shared/LoadingIndicator.vue'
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
const composer = useTemplateRef('composer')
const directory = useTemplateRef('directory')
const suggestions = ['今天还有哪些任务要处理？', '帮我起草一个代取快递的任务', '仙林校区有什么适合下课后接的任务？']

const connectionNotice = computed(() => {
  if (!thread.value) return undefined
  const { view, log, controls } = thread.value
  if (view.error) return { text: view.error, tone: 'error' } as const
  if (view.steerUnconfirmed) return { text: '未能确认补充要求是否送达，请在执行结束后核对会话记录。', tone: 'warning' } as const
  if (!view.connected && log.state === 'running') {
    return { text: controls.viewer ? '其他窗口正在执行' : '助手正在执行', tone: 'info' } as const
  }
  return undefined
})

function send(confirmImportantActions: boolean) {
  void run(async () => {
    const input = takeDraft(draft.value)
    if (!input) return
    if (thread.value) {
      void thread.value.send(input)
      return
    }
    opening.value = input.message
    try {
      const target = await store.start(confirmImportantActions)
      void target.send(input)
    } catch (error) {
      opening.value = undefined
      input.restore()
      throw error
    }
    if (route.name === 'agent' && !id.value) await router.replace(drafts.target)
    opening.value = undefined
  })
}

function saveBeforeLeave() {
  const canvases = thread.value?.canvases
  if (canvases?.unsaved) return canvases.flush()
}

onBeforeRouteLeave(saveBeforeLeave)
onBeforeRouteUpdate((to, from) => {
  if (to.params.threadId !== from.params.threadId) return saveBeforeLeave()
})
useBeforeUnload(() => thread.value?.canvases.unsaved ?? false)

watch(thread, (value, _, onCleanup) => {
  if (route.name !== 'agent') return
  if (value) {
    value.canvases.attach()
    onCleanup(value.canvases.dispose)
  }
  drafts.active = id.value
  history.value = false
  if (value && (!opening.value || !value.view.loaded) && !value.view.busy && !value.view.error) void value.refresh()
}, { immediate: true })

onTabChange(change => {
  const current = thread.value
  if (change.kind === 'agent' && change.threadId === id.value && current && !current.view.connected && !current.view.busy && !current.view.error) {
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
    <ResizableColumns class="agent-main" name="agent-canvas" label="调整编辑区宽度" right
      :min="320" :initial="400" :max="720" :reserve="400" :disabled="overlay || !panel?.expanded">
      <ImageDropZone class="conversation" :disabled="composer?.reading" @files="files => composer?.attach(files)">
        <button v-if="compact" class="history-toggle" type="button" aria-label="历史会话" data-tip="历史会话" @click="history = true">
          <History :size="19" />
        </button>
        <header v-if="thread || opening">
          <h1>
            <AgentThreadMenu v-if="thread?.view.loaded" v-slot="{ busy }" :thread-id="id" :title="thread.view.title" placement="bottom-start">
              <button type="button" class="title" :disabled="busy">
                <span data-tip>{{ thread.view.title || '新对话' }}</span><ChevronDown :size="15" aria-hidden="true" />
              </button>
            </AgentThreadMenu>
            <span v-else-if="opening">新对话</span>
          </h1>
          <router-link v-if="compact" :to="{ name: 'agent', params: { threadId: '' } }" aria-label="新建对话"><SquarePen :size="18" /></router-link>
          <template v-if="thread?.canvases.directory.size && panel">
            <el-popover v-if="panel.editor && (!panel.expanded || !overlay)" :key="id" ref="directory"
              trigger="click" placement="bottom-end" :show-arrow="false" :offset="5" :width="320" :popper-style="{ padding: '4px', borderRadius: '14px', maxWidth: '94vw' }">
              <template #reference>
                <button type="button" class="panel-action" aria-label="画布列表" data-tip="画布列表"><List :size="18" /></button>
              </template>
              <CanvasDirectory class="floating" :thread="thread" @select="directory?.hide()" @keydown.esc="directory?.hide()" />
            </el-popover>
            <button v-if="!panel.expanded" type="button" class="panel-action" aria-label="编辑区" data-tip="展开编辑区"
              @click="panel.expanded = true"><PanelRightOpen :size="18" /></button>
          </template>
        </header>
        <AgentTimeline v-if="thread && (thread.log.items.length || thread.log.pending.length || thread.view.cancelled)" :key="id" :thread="thread" />
        <div v-else-if="opening && !thread" class="opening">
          <AgentUserMessage v-bind="opening" />
          <RunActivity />
        </div>
        <div v-else-if="thread && !thread.view.loaded" class="opening">
          <LoadingIndicator v-if="thread.view.loading" layout="messages" />
        </div>
        <div v-else class="empty">
          <img :src="boat" width="168" alt="" />
          <h2>今天想办点什么？</h2>
          <button v-for="text of suggestions" :key="text" type="button" :disabled="creating || thread?.view.busy" @click="draft.text += text">
            {{ text }}<ArrowUpRight :size="16" />
          </button>
        </div>
        <template v-if="thread">
          <AgentNotice v-if="connectionNotice" v-bind="connectionNotice">
            <button v-if="!thread.view.connected" type="button" aria-label="重新加载" :disabled="thread.view.loading" @click="thread.refresh()">
              <LoadingIndicator v-if="thread.view.loading" />
              <template v-else>重新加载</template>
            </button>
          </AgentNotice>
          <AgentNotice v-if="thread.log.notice && thread.log.notice !== thread.view.error" :text="thread.log.notice" dismissible @dismiss="thread.log.notice = ''" />
        </template>
        <AgentComposer ref="composer" :key="draft.key" :draft="draft" :thread="thread" :creating="creating" @send="send" />
      </ImageDropZone>
      <template v-if="thread && panel && thread.canvases.directory.size">
        <el-drawer v-if="overlay" v-model="panel.expanded" :with-header="false" title="编辑区" size="min(96vw, 430px)" append-to-body body-class="agent-drawer-body">
          <CanvasPanel :key="id" :thread="thread" />
        </el-drawer>
        <CanvasPanel v-else-if="panel.expanded" :key="id" class="side-editor" :thread="thread" />
      </template>
    </ResizableColumns>
    <AgentSettings v-if="settings" v-model="settings" />
  </section>
</template>

<style scoped>
.agent-page { display: flex; height: 100%; }
:global(.el-drawer__body.agent-drawer-body) { padding: 0; }
.sidebar { width: var(--pane-width); }
.agent-main { flex: 1; display: grid; grid-template-columns: minmax(0, 1fr) auto; grid-template-rows: minmax(0, 1fr); }
.side-editor { width: var(--pane-width, 320px); }
.conversation { display: flex; flex-direction: column; }
header { display: flex; flex: none; align-items: center; min-height: 48px; padding: 0 16px; gap: 12px; }
header a, .panel-action { flex: none; }
header a { display: flex; color: var(--color-text-secondary); }
header .panel-action { padding: 7px; color: var(--color-text-secondary); }
.panel-action + .panel-action { margin-left: -8px; }
.floating { max-height: min(64dvh, 540px); }
h1 { display: flex; margin: 0 auto 0 0; min-width: 0; font-size: var(--font-size-base); font-weight: 500; }
h1 :deep(.el-dropdown) { min-width: 0; color: inherit; font: inherit; }
h1 span { white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.title, .history-toggle, .panel-action {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  background: transparent;
  color: inherit;
  border: 0;
  border-radius: var(--radius-control);
}
.title svg { flex: none; color: var(--color-text-muted); }
.title:hover, .title[aria-expanded="true"], .history-toggle:hover, .panel-action:hover, .panel-action[aria-expanded="true"] { background: var(--color-surface-hover); }
.history-toggle { position: absolute; top: 5px; left: 8px; padding: 10px; color: var(--color-text-secondary); }
.history-toggle + header { padding-left: 48px; }
.opening { display: flex; gap: 32px; flex: 1; flex-direction: column; width: min(100% - 40px, 760px); margin: 0 auto; padding: 24px 0; overflow: auto; }
.empty { display: grid; flex: 1; min-height: 0; overflow: auto; align-content: safe center; justify-items: center; padding: 24px 12px; }
.empty:has(h2) { grid-template-columns: fit-content(100%); justify-content: center; padding-top: clamp(24px, 8dvh, 72px); }
/* 补偿末尾全角问号的右侧留白。 */
h2 { margin: 12px 0 20px; padding-left: .45em; font-size: var(--font-size-xl); font-weight: 600; }
.empty button {
  position: relative;
  justify-self: stretch;
  padding: 10px 30px;
  text-align: left;
  text-wrap: balance;
  color: var(--color-text-secondary);
  background: none;
  border: 0;
  border-radius: var(--radius-control);
  font-size: var(--font-size-sm);
}
.empty button:hover { color: var(--color-brand); background: var(--color-brand-soft); }
.empty button svg { position: absolute; right: 10px; top: calc(50% - 8px); color: var(--color-brand); }
@media (hover: hover) {
  .empty button:not(:hover, :focus-visible) svg { opacity: 0; }
}
.notice { width: min(100% - 40px, 744px); margin: 0 auto 6px; }
@media (max-width: 780px) {
  header { padding-right: 14px; }
  .empty img { width: 128px; }
}
@media (max-height: 630px) { .empty img { display: none; } }
</style>
