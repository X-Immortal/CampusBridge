<script setup lang="ts">
import { computed, ref, useTemplateRef, watchPostEffect } from 'vue'
import { FileText, List, Maximize2, Minimize2, PanelRightClose, Plus, X } from '@lucide/vue'
import type { Conversation } from '@/composables/agent/thread'
import { useAction } from '@/composables/useRequest'
import CanvasDirectory from './CanvasDirectory.vue'
import InlineSurface from './InlineSurface.vue'
import AgentSurface from './AgentSurface.vue'
import StatusBanner from '@/components/shared/StatusBanner.vue'

const props = defineProps<{ thread: Conversation; resizable?: boolean }>()
const { editors, panel, select, toggle, resolve, flush } = props.thread.canvases
const editor = computed(() => panel.directory ? undefined : editors.get(panel.selected))
const tabs = computed(() => [...editors.values()].filter(item => item.open || item.id === panel.selected))
const maximized = ref(false)
const strip = useTemplateRef('strip')
const locked = computed(() => !props.thread.controls.canEdit)
const { run, busy } = useAction()

watchPostEffect(onCleanup => {
  const nav = strip.value
  const active = nav?.children[tabs.value.findIndex(item => item.id === panel.selected)]
  if (!nav || !active) return
  const observer = new ResizeObserver(() => active.scrollIntoView({ block: 'nearest', inline: 'nearest' }))
  observer.observe(nav)
  observer.observe(active)
  onCleanup(() => observer.disconnect())
})

function toggleCanvas(id: string) {
  const item = editors.get(id)
  if (item && !locked.value && !item.conflict) void run(() => toggle(item))
}

function retry() {
  const item = editor.value
  if (!item) return
  if (!item.surface || !item.dirty) void props.thread.refresh()
  else void run(() => flush(item))
}
</script>

<template>
  <aside class="canvas" :class="{ maximized: maximized && editor }" aria-label="编辑区">
    <header>
      <template v-if="editor">
        <nav ref="strip" aria-label="画布标签">
          <div v-for="item in tabs" :key="item.id" class="tab" :class="{ active: item.id === editor.id }">
            <button type="button" :aria-pressed="item.id === editor.id" :title="item.title" @click="select(item.id)">
              <FileText :size="15" /><span>{{ item.title }}</span>
            </button>
            <button v-if="item.open" type="button" class="close" :aria-label="'关闭画布 ' + item.title"
              title="关闭画布" :disabled="locked || busy || !!item.conflict" @click="toggleCanvas(item.id)"><X :size="14" /></button>
          </div>
        </nav>
        <button type="button" class="icon browse" aria-label="从列表选择画布" title="从列表选择画布" @click="thread.canvases.showDirectory()"><Plus :size="18" /></button>
        <el-button v-if="!editor.open" text size="small" type="primary" :disabled="locked || busy || !!editor.conflict" @click="toggleCanvas(editor.id)">重新打开</el-button>
        <button v-if="resizable" type="button" class="icon" :aria-label="maximized ? '还原编辑区' : '放大编辑区'"
          :title="maximized ? '还原编辑区' : '放大编辑区'" @click="maximized = !maximized">
          <Minimize2 v-if="maximized" :size="16" /><Maximize2 v-else :size="16" />
        </button>
      </template>
      <template v-else>
        <strong>画布</strong>
        <button v-if="panel.selected" type="button" class="icon active" aria-label="返回画布" title="返回画布" @click="panel.directory = false"><List :size="18" /></button>
      </template>
      <button type="button" class="icon" aria-label="收起编辑区" title="收起编辑区" @click="panel.expanded = false"><PanelRightClose :size="17" /></button>
    </header>
    <CanvasDirectory v-if="!editor" :canvases="thread.canvases" />
    <div v-else :key="editor.id" class="body">
      <StatusBanner v-if="editor.conflict" tone="warning" text="其他窗口已经修改了这份内容，请核对后选择保留的版本。">
        <details>
          <summary>查看最新版本</summary>
          <InlineSurface :item="editor.conflict" disabled :submitted="false" />
        </details>
        <div>
          <el-button size="small" :disabled="locked" @click="resolve(editor, false)">使用最新版本</el-button>
          <el-button size="small" type="primary" :disabled="locked" @click="resolve(editor, true)">保留我的编辑</el-button>
        </div>
      </StatusBanner>
      <StatusBanner v-else-if="editor.error" tone="danger" :text="editor.error">
        <el-button link type="primary" :disabled="locked" @click="retry">重试</el-button>
      </StatusBanner>
      <AgentSurface v-if="editor.surface" :surface="editor.surface" :readonly="locked || !editor.open || busy || !!editor.conflict" />
    </div>
  </aside>
</template>

<style scoped>
.canvas { height: 100%; display: flex; flex-direction: column; background: var(--color-surface); }
header { display: flex; align-items: center; gap: 3px; min-height: 48px; padding: 6px 10px; border-bottom: 1px solid var(--color-divider); }
strong { margin-right: auto; padding-left: 8px; font-weight: 600; }
header nav { display: flex; overflow-x: auto; scrollbar-width: none; gap: 3px; }
header .el-button { flex: none; }
button {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: 0;
  color: inherit;
  background: transparent;
}
button:disabled { opacity: .45; }
button:focus-visible { outline-offset: -2px; }
.icon { width: 32px; height: 32px; border-radius: 50%; color: var(--color-text-secondary); }
.browse { margin-right: auto; }
.tab {
  display: flex;
  align-items: center;
  flex: none;
  max-width: min(210px, 100%);
  border-radius: var(--radius-control);
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}
.tab > button:first-child { flex: 1; height: 32px; gap: 6px; padding: 0 8px; }
.tab svg { flex: none; }
.tab span { white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.tab:hover, .icon:hover { background: var(--color-surface-hover); }
.active { color: var(--color-brand); background: var(--color-brand-soft); }
.tab.active { box-shadow: inset 0 -2px var(--color-brand-light-5); }
.close { width: 22px; height: 22px; margin: 0 5px 0 -4px; border-radius: 6px; }
.close:hover:not(:disabled) { background: var(--color-brand-glow); }
.body { flex: 1; overflow: auto; padding: 18px; }
details { width: 100%; }
.status-banner { margin-bottom: 16px; }
</style>
