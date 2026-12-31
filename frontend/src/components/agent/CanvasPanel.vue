<script setup lang="ts">
import { computed } from 'vue'
import { PanelRightClose } from '@lucide/vue'
import type { Conversation } from '@/composables/agent/thread'
import { useAction } from '@/composables/useRequest'
import InlineSurface from './InlineSurface.vue'
import AgentSurface from './AgentSurface.vue'
import StatusBanner from '@/components/shared/StatusBanner.vue'

const props = defineProps<{ thread: Conversation }>()
const { editors, panel, toggle, resolve, flush } = props.thread.canvases
const editor = computed(() => editors.get(panel.selected) ?? editors.values().next().value)
const locked = computed(() => props.thread.log.state !== 'idle' || props.thread.view.busy || !!props.thread.view.error)
const { run, busy } = useAction()

function retry() {
  const item = editor.value
  if (!item) return
  if (!item.surface || !item.dirty) void props.thread.refresh()
  else void run(() => flush(item))
}
</script>

<template>
  <aside v-if="editor" class="canvas" aria-label="编辑区">
    <header>
      <strong>编辑区</strong>
      <el-select v-if="editors.size > 1" v-model="panel.selected" aria-label="选择编辑内容" size="small">
        <el-option v-for="(item, index) in [...editors.values()]" :key="item.id" :value="item.id" :label="'文档 ' + (index + 1) + (item.open ? '' : '（已关闭）')" />
      </el-select>
      <el-button link aria-label="收起编辑区" @click="panel.expanded = false"><PanelRightClose :size="18" /></el-button>
    </header>
    <div class="body">
      <StatusBanner v-if="editor.conflict" tone="warning" text="其他窗口已经修改了这份内容，请核对后选择保留的版本。">
        <details>
          <summary>查看最新版本</summary>
          <InlineSurface :item="editor.conflict" disabled :building="false" :submitted="false" />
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
    <footer>
      <span aria-live="polite">{{ !editor.open ? '已关闭' : editor.saving ? '正在保存…' : editor.dirty ? '尚未保存' : locked ? '只读' : '已保存到对话' }}</span>
      <el-button link type="primary" :disabled="locked || busy || !!editor.conflict" @click="run(() => toggle(editor!))">
        {{ editor.open ? '关闭编辑' : '重新打开' }}
      </el-button>
    </footer>
  </aside>
</template>

<style scoped>
.canvas { height: 100%; display: flex; flex-direction: column; background: var(--color-surface); border-left: 1px solid var(--color-divider); }
header, footer { display: flex; align-items: center; gap: 14px; padding: 12px 16px; }
header { min-height: 56px; border-bottom: 1px solid var(--color-divider); }
header strong { flex: none; margin-right: auto; }
.body { flex: 1; overflow: auto; padding: 18px; }
footer { justify-content: space-between; border-top: 1px solid var(--color-divider); font-size: var(--font-size-sm); color: var(--color-text-muted); }
details { width: 100%; }
.status-banner { margin-bottom: 16px; }
</style>
