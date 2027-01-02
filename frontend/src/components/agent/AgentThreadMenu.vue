<script setup lang="ts">
import { Pencil, Trash2 } from '@lucide/vue'
import { ElMessageBox } from 'element-plus'
import { useAgentStore } from '@/stores/agent'
import { useAction } from '@/composables/useRequest'

defineProps<{ threadId: string; title?: string | null; placement: 'bottom-start' | 'bottom-end' }>()
const emit = defineEmits<{ removed: [] }>()
const store = useAgentStore()
const { busy, run } = useAction()

async function rename(id: string, currentTitle: string) {
  const result = await ElMessageBox.prompt('对话标题', '重命名对话', {
    inputValue: currentTitle, roundButton: true, confirmButtonText: '保存', cancelButtonText: '取消',
    inputValidator: value => {
      const title = value?.trim()
      if (!title) return '请输入对话标题'
      return Array.from(title).length <= 120 || '标题最多 120 个字符'
    }
  }).catch(() => null)
  if (result && result.value.trim() !== currentTitle) {
    await run(() => store.rename(id, result.value.trim()))
  }
}

async function remove(id: string) {
  const confirmed = await ElMessageBox.confirm('删除后，这段对话将从历史列表中移除，无法恢复。', '删除对话？', {
    confirmButtonText: '删除', cancelButtonText: '取消', confirmButtonType: 'danger', roundButton: true
  }).catch(() => false)
  if (confirmed) await run(async () => {
    if (await store.archive(id)) emit('removed')
  })
}
</script>

<template>
  <el-dropdown trigger="click" :placement="placement" :disabled="busy">
    <slot :busy="busy" />
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item :icon="Pencil" @click="rename(threadId, title ?? '')">重命名</el-dropdown-item>
        <el-dropdown-item :icon="Trash2" divided @click="remove(threadId)"><span class="is-danger">删除</span></el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<style scoped>
.is-danger { color: var(--color-danger-text); }
</style>
