<script setup lang="ts">
import { onMounted } from 'vue'
import { ElMessageBox } from 'element-plus'
import { assistantSettings, clearMemories, type AgentSchema } from '@/api/agent'
import { useAction, useRequest } from '@/composables/useRequest'
import LoadingIndicator from '@/components/shared/LoadingIndicator.vue'
import AgentNotice from './AgentNotice.vue'

type Settings = AgentSchema<'AssistantSettings'>
const visible = defineModel<boolean>({ required: true })
const { data, error, load } = useRequest<Settings>()
const { busy, run } = useAction()

onMounted(() => load(assistantSettings))
function updateMemory(memoryEnabled: boolean) {
  void run(async () => { data.value = await assistantSettings({ memoryEnabled }) })
}

async function clear() {
  const confirmed = await ElMessageBox.confirm('清空后无法恢复。聊天记录和开关设置会保留，原对话仍可引用先前读到的内容。', '清空全部记忆？', {
    confirmButtonText: '清空记忆', cancelButtonText: '取消', confirmButtonType: 'danger', roundButton: true
  }).catch(() => false)
  if (confirmed) await run(clearMemories, '已清空全部记忆')
}
</script>

<template>
  <el-dialog v-model="visible" title="助手设置" width="min(92vw, 560px)" align-center append-to-body>
    <AgentNotice v-if="error" :text="error">
      <button type="button" @click="load(assistantSettings)">重试</button>
    </AgentNotice>
    <template v-else-if="data">
      <div class="setting">
        <strong>长期记忆</strong>
        <el-switch class="action" aria-label="长期记忆" :model-value="data.memoryEnabled" :disabled="busy"
          @change="updateMemory($event === true)" />
        <p>{{ data.memoryEnabled
          ? '助手能在不同对话中记住你的偏好。'
          : '暂停读取和新增记忆，已有记忆会保留。' }}</p>
      </div>
      <div class="setting">
        <strong>已保存的记忆</strong>
        <button type="button" class="action clear" :disabled="busy" @click="clear">清空全部记忆</button>
        <p>{{ data.memoryEnabled
          ? '可在对话中查看、更正或删除单条记忆。'
          : '清空后无法恢复，聊天记录会保留。' }}</p>
      </div>
    </template>
    <div v-else class="placeholder"><LoadingIndicator layout="preferences" /></div>
  </el-dialog>
</template>

<style scoped>
.placeholder { min-height: 146px; }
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
.clear {
  padding: 0 12px;
  min-height: 34px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  border-radius: var(--radius-pill);
  border: 1px solid var(--color-danger-border);
  color: var(--color-danger);
  background: transparent;
}
.clear:hover { background: var(--color-danger-bg); }
.clear:disabled { opacity: .55; cursor: not-allowed; }
@media (max-width: 540px) {
  .setting { gap: 6px 8px; padding-block: 14px; }
  .action { grid-row: 1; }
  .setting p { grid-column: 1 / -1; }
}
</style>
