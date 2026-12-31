<script setup lang="ts">
import { ref, watch } from 'vue'
import { Search } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Reference } from '@/api/agent'
import type { Schema } from '@/api/types'
import { usePageBounds } from '@/composables/useQueryPage'
import { useRequest } from '@/composables/useRequest'
import PagePagination from '@/components/shared/PagePagination.vue'
import LoadState from '@/components/shared/LoadState.vue'

const visible = defineModel<boolean>({ required: true })
const props = defineProps<{ references: Reference[]; disabled: boolean }>()
defineEmits<{ select: [item: Reference] }>()
const page = ref(1)
const keyword = ref('')
const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof listContent>>>()
function reload() {
  void load(() => listContent({ keyword: keyword.value.trim() || undefined, page: page.value, size: 8 }))
}
watch(keyword, (_, __, cleanup) => {
  const timer = setTimeout(() => {
    if (page.value !== 1) page.value = 1
    else reload()
  }, 250)
  cleanup(() => clearTimeout(timer))
})
watch(page, reload, { immediate: true })
usePageBounds(page, data)
function included(item: Schema<'ContentItemView'>) {
  return props.references.some(ref => item.itemType === 'TASK'
    ? ref.type === 'task' && ref.taskId === item.sourceId
    : ref.type === 'post' && ref.postId === item.sourceId)
}
</script>

<template>
  <el-dialog v-model="visible" title="添加引用" width="min(94vw, 500px)" append-to-body align-center>
    <el-input v-model="keyword" aria-label="搜索任务或帖子" placeholder="搜索任务或帖子" clearable :prefix-icon="Search" maxlength="100" />
    <div class="results">
      <LoadState :loading="loading" :error="error" :empty="!data?.items.length" empty-text="没有找到相关任务或帖子" @retry="reload">
        <button v-for="item of data?.items" :key="item.itemType + item.sourceId" type="button" :disabled="disabled || included(item)"
          @click="$emit('select', item.itemType === 'TASK' ? { type: 'task', taskId: item.sourceId } : { type: 'post', postId: item.sourceId })">
          <span>{{ item.itemType === 'TASK' ? '任务' : '帖子' }} #{{ item.sourceId }}</span>
          <strong>{{ item.title }}</strong>
          <span>{{ included(item) ? '已添加' : '添加' }}</span>
        </button>
      </LoadState>
    </div>
    <PagePagination v-model="page" :total="data?.total" :size="8" variant="simple" />
    <template #footer><el-button type="primary" @click="visible = false">完成</el-button></template>
  </el-dialog>
</template>

<style scoped>
.results { max-height: 48dvh; overflow: auto; margin-block: 10px; }
button { display: flex; align-items: center; gap: 10px; width: 100%; text-align: left; padding: 10px 6px; background: transparent; border: 0; border-bottom: 1px solid var(--color-divider); color: var(--color-text-muted); }
button:hover { background: var(--color-surface-hover); }
strong { flex: 1; font-weight: 500; color: var(--color-text); overflow-wrap: anywhere; }
button:not(:disabled) span:last-child { color: var(--color-brand); }
</style>
