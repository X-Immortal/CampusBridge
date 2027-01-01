<script setup lang="ts">
import { computed } from 'vue'
import { ChevronLeft, Ellipsis, PanelRightClose, X } from '@lucide/vue'
import type { Conversation } from '@/composables/agent/thread'
import { useAction } from '@/composables/useRequest'
import CanvasDirectory from './CanvasDirectory.vue'
import InlineSurface from './InlineSurface.vue'
import AgentSurface from './AgentSurface.vue'
import StatusBanner from '@/components/shared/StatusBanner.vue'

const props = defineProps<{ thread: Conversation }>()
const { editors, panel, showDirectory, switchCanvas, resolve, flush } = props.thread.canvases
const editor = computed(() => panel.directory ? undefined : editors.get(panel.activeId))
const locked = computed(() => !props.thread.controls.canEdit)
const { run, busy } = useAction()

function retry() {
  const item = editor.value
  if (!item) return
  if (!item.surface || !item.dirty) void props.thread.refresh()
  else void run(() => flush(item))
}
</script>

<template>
  <aside class="canvas" aria-label="编辑区">
    <header>
      <template v-if="editor">
        <button type="button" aria-label="返回画布列表" title="返回画布列表" @click="showDirectory"><ChevronLeft :size="19" /></button>
        <strong :title="editor.title">{{ editor.title }}</strong>
        <el-dropdown trigger="click" placement="bottom-end" :disabled="locked || busy || !!editor.conflict">
          <button type="button" aria-label="画布操作" title="画布操作" :disabled="locked || busy || !!editor.conflict"><Ellipsis :size="18" /></button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item :icon="X" @click="switchCanvas(null)">关闭画布</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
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
          <el-button size="small" :disabled="locked" @click="resolve(editor, false)">使用最新版本</el-button>
          <el-button size="small" type="primary" :disabled="locked" @click="resolve(editor, true)">保留我的编辑</el-button>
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
header .el-dropdown { flex: none; }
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
header button:hover:not(:disabled), header button[aria-expanded="true"] { background: var(--color-surface-hover); }
.body { flex: 1; overflow: auto; padding: 18px; }
details { width: 100%; }
.status-banner { margin-bottom: 16px; }
</style>
