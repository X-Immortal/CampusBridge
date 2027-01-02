<script setup lang="ts">
import { computed } from 'vue'
import { ChevronLeft, PanelRightClose } from '@lucide/vue'
import type { Conversation } from '@/composables/agent/thread'
import { useAction } from '@/composables/useRequest'
import CanvasDirectory from './CanvasDirectory.vue'
import InlineSurface from './InlineSurface.vue'
import AgentSurface from './AgentSurface.vue'
import StatusBanner from '@/components/shared/StatusBanner.vue'

const props = defineProps<{ thread: Conversation }>()
const { directory, panel, switchCanvas, resolve, flush } = props.thread.canvases
const editor = computed(() => panel.editor)
const title = computed(() => editor.value && directory.get(editor.value.id)?.title)
const locked = computed(() => !props.thread.controls.canEdit)
const { run, busy } = useAction()

function retry() {
  const item = editor.value
  if (!item) return
  if (!item.surface || !item.dirty) void props.thread.refresh()
  else void run(flush)
}
</script>

<template>
  <aside class="canvas" aria-label="编辑区">
    <header>
      <template v-if="editor">
        <button type="button" aria-label="返回画布列表" title="关闭当前画布并返回列表"
          :disabled="locked || busy || !!editor.conflict" @click="switchCanvas(null)"><ChevronLeft :size="19" /></button>
        <strong :title="title">{{ title }}</strong>
      </template>
      <strong v-else class="heading">会话画布</strong>
      <button type="button" aria-label="收起编辑区" title="收起编辑区" @click="panel.expanded = false"><PanelRightClose :size="17" /></button>
    </header>
    <CanvasDirectory v-if="!editor" :thread="thread" />
    <div v-else :key="editor.id" class="body">
      <StatusBanner v-if="editor.conflict" tone="warning" text="其他窗口已经修改了这份内容，请核对后选择保留的版本。">
        <details>
          <summary>查看最新版本</summary>
          <InlineSurface :item="editor.conflict" disabled :submitted="false" />
        </details>
        <div>
          <el-button size="small" :disabled="locked" @click="resolve(false)">使用最新版本</el-button>
          <el-button size="small" type="primary" :disabled="locked" @click="resolve(true)">保留我的编辑</el-button>
        </div>
      </StatusBanner>
      <StatusBanner v-else-if="editor.error" tone="danger" :text="editor.error">
        <el-button link type="primary" :disabled="locked" @click="retry">重试</el-button>
      </StatusBanner>
      <AgentSurface v-if="editor.surface" :surface="editor.surface" :readonly="locked || busy || !!editor.conflict" />
    </div>
  </aside>
</template>

<style scoped>
.canvas { height: 100%; display: flex; flex-direction: column; background: var(--color-surface); }
header { display: flex; align-items: center; gap: 3px; min-height: 48px; padding: 6px 10px; border-bottom: 1px solid var(--color-divider); }
strong { margin-right: auto; font-weight: 600; white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.heading { padding-left: 8px; }
header button {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: 0;
  border-radius: var(--radius-control);
  color: var(--color-text-secondary);
  background: transparent;
}
header button:disabled { opacity: .45; }
header button:hover:not(:disabled) { background: var(--color-surface-hover); }
.body { flex: 1; overflow: auto; padding: 18px; }
details { width: 100%; }
.status-banner { margin-bottom: 16px; }
</style>
