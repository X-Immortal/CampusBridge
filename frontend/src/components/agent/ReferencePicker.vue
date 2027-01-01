<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ArrowLeft, ChevronRight, Search } from '@lucide/vue'
import type { Reference } from '@/api/agent'
import { referenceLabel } from '@/composables/agent/references'
import { referenceOptions, type ReferenceOption, type ReferenceScope } from '@/composables/agent/referenceOptions'
import { usePageBounds } from '@/composables/useQueryPage'
import { useRequest } from '@/composables/useRequest'
import PagePagination from '@/components/shared/PagePagination.vue'
import LoadState from '@/components/shared/LoadState.vue'

const props = defineProps<{ kind: Reference['type']; name: string; references: Reference[] }>()
const emit = defineEmits<{ select: [item: Reference]; close: [] }>()
const visible = ref(true)
const scope = ref<ReferenceScope>(props.kind === 'application' ? 'received' : 'campus')
const page = ref(1)
const keyword = ref('')
const search = ref('')
const path = ref<{ item: ReferenceOption; page: number }[]>([])
const parent = computed(() => path.value.at(-1)?.item)
const next = computed(() => {
  if (parent.value) return ''
  if (props.kind === 'reply') return '帖子'
  if (props.kind === 'proof' || props.kind === 'negotiation' || scope.value === 'received') return '任务'
  return ''
})
const placeholder = computed(() => props.kind === 'user' ? '输入同学昵称' : '搜索' + (next.value || props.name))

const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof referenceOptions>>>()
const rows = computed(() => {
  const selected = new Set(props.references.map(referenceLabel))
  return data.value?.items.map(item => {
    const label = referenceLabel(item.target)
    return { item, label, added: selected.has(label) }
  })
})
function reload() {
  void load(() => referenceOptions(props.kind, parent.value?.target, scope.value, {
    keyword: search.value || undefined, page: page.value, size: 8
  }))
}
function open(item: ReferenceOption) {
  path.value.push({ item, page: page.value })
  page.value = 1
}
function back() {
  page.value = path.value.pop()?.page ?? 1
}
watch(keyword, (_, __, cleanup) => {
  const timer = setTimeout(() => { search.value = keyword.value.trim() }, 250)
  cleanup(() => clearTimeout(timer))
})
watch([search, scope], () => { page.value = 1 })
watch([page, parent, scope, search], reload, { immediate: true })
usePageBounds(page, data)
</script>

<template>
  <el-dialog v-model="visible" :title="'添加' + name" width="min(94vw, 500px)" append-to-body align-center @closed="emit('close')">
    <button v-if="parent" class="back" type="button" @click="back">
      <ArrowLeft :size="17" />返回<span>{{ parent.title }}</span>
    </button>
    <template v-else>
      <el-radio-group v-if="kind === 'task'" v-model="scope" aria-label="任务范围">
        <el-radio-button value="campus">校园任务</el-radio-button>
        <el-radio-button value="mine">我的任务</el-radio-button>
      </el-radio-group>
      <el-radio-group v-if="kind === 'application'" v-model="scope" aria-label="申请方向">
        <el-radio-button value="received">我收到的</el-radio-button>
        <el-radio-button value="sent">我发出的</el-radio-button>
      </el-radio-group>
      <el-input v-model="keyword" :aria-label="placeholder" :placeholder="placeholder" clearable :prefix-icon="Search" maxlength="100" />
      <p v-if="next" class="muted">先选择{{ next }}，再选择{{ name }}</p>
    </template>
    <div class="results" :key="parent ? referenceLabel(parent.target) : kind">
      <LoadState :loading="loading" :error="error" :empty="!data?.items.length" :empty-text="'暂无相关' + (next || name)" @retry="reload">
        <div v-for="{ item, label, added } in rows" :key="label" class="row">
          <button type="button" :disabled="!next && added" @click="next ? open(item) : emit('select', item.target)">
            <span class="summary">
              <strong>{{ item.title }}</strong>
              <span>{{ label }}<template v-if="item.detail"> · {{ item.detail }}</template></span>
            </span>
            <ChevronRight v-if="next" :size="17" />
            <span v-else>{{ added ? '已添加' : '添加' }}</span>
          </button>
          <el-button v-if="item.children" link type="primary" @click="open(item)">查看 {{ item.children }} 条回复</el-button>
        </div>
      </LoadState>
    </div>
    <PagePagination v-model="page" :total="data?.total" :size="data?.size" variant="simple" />
    <template #footer><el-button type="primary" @click="visible = false">完成</el-button></template>
  </el-dialog>
</template>

<style scoped>
.el-radio-group { margin-bottom: 12px; }
p { margin: 12px 0 0; }
.results { max-height: 46dvh; overflow: auto; margin-block: 10px; }
.row { display: flex; align-items: center; border-bottom: 1px solid var(--color-divider); }
.row > button:first-child, .back { display: flex; align-items: center; gap: 10px; flex: 1; min-width: 0; text-align: left; padding: 10px 6px; background: transparent; border: 0; color: var(--color-text-muted); }
.row > button:first-child:hover:not(:disabled), .back:hover { background: var(--color-surface-hover); }
.summary { flex: 1; min-width: 0; }
.summary > *, .back span { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
strong { font-weight: 500; color: var(--color-text); }
.summary span { margin-top: 3px; font-size: var(--font-size-sm); }
.row > button:first-child:not(:disabled) > span:last-child, .back { color: var(--color-brand); }
.back { width: 100%; white-space: nowrap; }
.back span { flex: 1; }
</style>
