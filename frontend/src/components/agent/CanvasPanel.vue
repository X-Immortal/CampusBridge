<script setup lang="ts">
import { computed } from 'vue'
import { Check, ChevronDown, Ellipsis, PanelRightClose, X } from '@lucide/vue'
import type { Conversation } from '@/composables/agent/thread'
import { useAction } from '@/composables/useRequest'
import InlineSurface from './InlineSurface.vue'
import AgentSurface from './AgentSurface.vue'
import StatusBanner from '@/components/shared/StatusBanner.vue'

const props = defineProps<{ thread: Conversation }>()
const { editors, panel, select, toggle, resolve, flush } = props.thread.canvases
const editor = computed(() => editors.get(panel.selected) ?? editors.values().next().value)
const locked = computed(() => !props.thread.controls.canEdit)
const { run, busy } = useAction()
const disabled = computed(() => locked.value || busy.value || !!editor.value?.conflict)

function toggleCanvas() {
  const item = editor.value
  if (item && !disabled.value) void run(() => toggle(item))
}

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
      <el-dropdown v-if="editors.size > 1" class="picker" trigger="click" placement="bottom-start" :max-height="360" @command="select">
        <button type="button" class="title" :title="editor.title">
          <span>{{ editor.title }}</span><ChevronDown :size="15" />
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item v-for="item in editors.values()" :key="item.id" :command="item.id">
              <span class="option" :class="{ selected: item.id === editor.id }">
                <span class="name">{{ item.title }}</span>
                <small v-if="!item.open">已关闭</small>
                <Check v-if="item.id === editor.id" :size="15" aria-label="当前画布" />
                <small class="summary">{{ item.summary }}</small>
              </span>
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
      <strong v-else class="name" :title="editor.summary">{{ editor.title }}</strong>
      <el-dropdown v-if="editor.open" trigger="click" placement="bottom-end" :disabled="disabled">
        <button type="button" class="icon" aria-label="画布操作" title="画布操作" :disabled="disabled"><Ellipsis :size="18" /></button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item :icon="X" @click="toggleCanvas">关闭画布</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
      <el-button v-else text type="primary" size="small" :disabled="disabled" @click="toggleCanvas">重新打开</el-button>
      <button type="button" class="icon" aria-label="收起编辑区" title="收起编辑区" @click="panel.expanded = false"><PanelRightClose :size="17" /></button>
    </header>
    <div class="body">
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
header { display: flex; align-items: center; gap: 4px; min-height: 56px; padding: 10px 12px; border-bottom: 1px solid var(--color-divider); }
header > .name, .picker { min-width: 0; margin-right: auto; }
header > .name { padding-left: 8px; }
header > .el-button, header > .el-dropdown:not(.picker) { flex: none; }
button { display: inline-flex; align-items: center; justify-content: center; gap: 6px; height: 32px; padding: 0 8px; border: 0; border-radius: var(--radius-control); color: var(--color-text-secondary); background: transparent; cursor: pointer; }
button:hover:not(:disabled), button[aria-expanded="true"] { background: var(--color-surface-hover); }
button:disabled { opacity: 0.45; cursor: default; }
.icon { flex: none; width: 32px; }
.title { min-width: 0; max-width: 100%; font-size: var(--font-size-base); font-weight: 600; color: var(--color-text); }
.title svg { flex: none; color: var(--color-text-muted); }
.title span, .name { overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.option { display: grid; grid-template-columns: minmax(0, 1fr) auto auto; align-items: center; gap: 3px 6px; width: min(288px, 100vw - 76px); padding: 5px 0; line-height: 1.5; }
.option .name { font-weight: 500; }
.option.selected { color: var(--color-brand); }
.option small { color: var(--color-text-muted); }
.summary { grid-column: 1 / -1; white-space: normal; overflow-wrap: anywhere; }
.body { flex: 1; overflow: auto; padding: 18px; }
details { width: 100%; }
.status-banner { margin-bottom: 16px; }
</style>
