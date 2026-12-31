<script setup lang="ts">
import { onMounted } from 'vue'
import { ElMessageBox } from 'element-plus'
import { assistantSettings, clearMemories, type AgentSchema } from '@/api/agent'
import { useAction, useRequest } from '@/composables/useRequest'
import StatusBanner from '@/components/shared/StatusBanner.vue'

type Settings = AgentSchema<'AssistantSettings'>
const visible = defineModel<boolean>({ required: true })
const { data, error, load } = useRequest<Settings>()
const { busy, run } = useAction()
const options = [
  { key: 'confirmImportantActions', title: '重要操作执行前确认', hint: '开启后，发布任务、接单、验收、发帖等操作需要你逐项同意。关闭后助手可直接办理。' },
  { key: 'memoryEnabled', title: '长期记忆', hint: '助手可在不同对话中记住你的偏好。关闭后暂停使用和积累记忆，已有记忆会保留。' }
] as const

onMounted(() => load(assistantSettings))
function update(key: keyof Settings, value: boolean) {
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
  <el-dialog v-model="visible" title="助手设置" width="min(92vw, 480px)" align-center append-to-body>
    <StatusBanner v-if="error" tone="danger" :text="error">
      <el-button link type="primary" @click="load(assistantSettings)">重试</el-button>
    </StatusBanner>
    <template v-else-if="data">
      <div v-for="option in options" :key="option.key" class="setting">
        <div><strong>{{ option.title }}</strong><p>{{ option.hint }}</p></div>
        <el-switch :aria-label="option.title" :model-value="data[option.key]" :disabled="busy"
          @change="update(option.key, $event === true)" />
      </div>
      <p>你可以在对话中查看、更正或删除某条记忆。</p>
      <el-button link type="danger" :disabled="busy" @click="clear">清空全部记忆</el-button>
    </template>
    <span v-else>正在读取设置…</span>
  </el-dialog>
</template>

<style scoped>
.setting { display: flex; justify-content: space-between; gap: 22px; padding: 16px 0; border-bottom: 1px solid var(--color-divider); }
strong { color: var(--color-text); font-size: var(--font-size-base); }
p { margin: 8px 0; line-height: 1.65; color: var(--color-text-muted); }
</style>
