<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { Check, ChevronDown } from '@lucide/vue'
import { ElMessageBox } from 'element-plus'
import { assistantSettings, clearMemories, type AgentSchema } from '@/api/agent'
import { useAction, useRequest } from '@/composables/useRequest'
import StatusBanner from '@/components/shared/StatusBanner.vue'

type Settings = AgentSchema<'AssistantSettings'>
const visible = defineModel<boolean>({ required: true })
const { data, error, load } = useRequest<Settings>()
const { busy, run } = useAction()
const confirmMode = {
  confirm: true, label: '逐项确认', hint: '每项重要操作都先征求你的同意。',
  description: '发布任务、接单、验收等需你先确认。'
}
const directMode = {
  confirm: false, label: '直接办理', hint: '助手直接执行重要操作，不再询问。',
  description: '助手可直接发布任务、接单、验收等。'
}
const currentMode = computed(() => data.value?.confirmImportantActions ? confirmMode : directMode)

onMounted(() => load(assistantSettings))
function update(key: keyof Settings, value: boolean) {
  if (data.value?.[key] === value) return
  void run(async () => { data.value = await assistantSettings({ [key]: value }) })
}

async function clear() {
  const confirmed = await ElMessageBox.confirm('清空后无法恢复。聊天记录和开关设置会保留，原对话仍可引用先前读到的内容。', '清空全部记忆？', {
    confirmButtonText: '清空记忆', cancelButtonText: '取消', type: 'warning'
  }).catch(() => false)
  if (confirmed) await run(clearMemories, '已清空全部记忆')
}
</script>

<template>
  <el-dialog v-model="visible" title="助手设置" width="min(92vw, 560px)" align-center append-to-body>
    <StatusBanner v-if="error" tone="danger" :text="error">
      <el-button link type="primary" @click="load(assistantSettings)">重试</el-button>
    </StatusBanner>
    <template v-else-if="data">
      <div class="setting">
        <strong>重要操作确认</strong>
        <el-dropdown class="action" trigger="click" placement="bottom-end" :disabled="busy" :show-arrow="false" :offset="6">
          <button type="button" class="control" :class="{ direct: !data.confirmImportantActions }"
            :disabled="busy" aria-label="重要操作确认" aria-describedby="approval-mode">
            <span id="approval-mode">{{ currentMode.label }}</span>
            <ChevronDown :size="15" aria-hidden="true" />
          </button>
          <template #dropdown>
            <el-dropdown-menu class="modes">
              <el-dropdown-item v-for="mode in [confirmMode, directMode]" :key="mode.label" class="mode"
                :class="{ selected: currentMode === mode }"
                @click="update('confirmImportantActions', mode.confirm)">
                <div>
                  <strong>{{ mode.label }}</strong>
                  <p>{{ mode.hint }}</p>
                </div>
                <Check v-if="currentMode === mode" :size="16" aria-label="当前选择" />
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <p>{{ currentMode.description }}</p>
      </div>
      <div class="setting">
        <strong>长期记忆</strong>
        <el-switch class="action" aria-label="长期记忆" :model-value="data.memoryEnabled" :disabled="busy"
          @change="update('memoryEnabled', $event === true)" />
        <p>{{ data.memoryEnabled
          ? '助手能在不同对话中记住你的偏好。'
          : '暂停读取和新增记忆，已有记忆会保留。' }}</p>
      </div>
      <div class="setting">
        <strong>已保存的记忆</strong>
        <button type="button" class="action control clear" :disabled="busy" @click="clear">清空全部记忆</button>
        <p>{{ data.memoryEnabled
          ? '可在对话中查看、更正或删除单条记忆。'
          : '清空后无法恢复，聊天记录会保留。' }}</p>
      </div>
    </template>
    <span v-else>正在读取设置…</span>
  </el-dialog>
</template>

<style scoped>
.setting {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 4px 18px;
  align-items: center;
  padding: 18px 0;
}
.setting:first-child { padding-top: 4px; }
.setting:last-child { padding-bottom: 2px; }
.setting + .setting { border-top: 1px solid var(--color-divider); }
.action { grid-area: 1 / 2 / 3; }
strong { font-size: var(--font-size-base); font-weight: 600; color: var(--color-text); }
p { margin: 0; font-size: var(--font-size-sm); color: var(--color-text-muted); line-height: 1.6; }
.control {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 0 12px;
  min-height: 34px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  border-radius: var(--radius-pill);
  border: 1px solid var(--control-border);
  color: var(--color-text);
  background: transparent;
}
.control:is(:hover, [aria-expanded="true"]) { background: var(--color-surface-hover); }
.control.direct { color: var(--color-warning-text); border-color: var(--color-warning-border); }
.control.clear { color: var(--color-danger); border-color: var(--color-danger-border); }
.control.clear:hover { background: var(--color-danger-bg); }
.control:disabled { opacity: .55; cursor: not-allowed; }
.modes { padding: 5px; width: min(286px, calc(92vw - 42px)); }
.modes :deep(.mode) { padding: 10px 12px; border-radius: var(--radius-control); justify-content: space-between; gap: 8px; }
.mode strong { font-size: var(--font-size-sm); }
.mode p { margin-top: 2px; font-size: var(--font-size-xs); }
.modes :deep(.mode.selected), .mode.selected strong { color: var(--color-brand); }
.mode svg { flex: none; margin: 0; }
@media (max-width: 540px) {
  .setting { gap: 6px 8px; padding-block: 14px; }
  .action { grid-row: 1; }
  .setting p { grid-column: 1 / -1; }
}
</style>
