<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ArrowLeft, Check, ChevronRight, LayoutGrid, List, Search } from '@lucide/vue'
import type { Reference } from '@/api/agent'
import { namedReference, referenceKey, referenceKinds } from '@/composables/agent/references'
import { referenceOptions, type ReferenceOption, type ReferenceScope } from '@/composables/agent/referenceOptions'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import LoadState from '@/components/shared/LoadState.vue'

const props = defineProps<{ kind: Reference['type']; references: Reference[] }>()
const emit = defineEmits<{ select: [item: Reference]; close: [] }>()
const visible = ref(true)
const grid = ref(false)
const name = computed(() => referenceKinds[props.kind].name)
const scope = ref<ReferenceScope>(props.kind === 'application' ? 'received' : 'campus')
const keyword = ref('')
const search = ref('')
const path = ref<ReferenceOption[]>([])
const parent = computed(() => path.value.at(-1))
const next = computed(() => {
  if (parent.value) return ''
  if (props.kind === 'reply') return '帖子'
  if (props.kind === 'proof' || props.kind === 'negotiation' || scope.value === 'received') return '任务'
  return ''
})
const placeholder = computed(() => props.kind === 'user' ? '输入同学昵称' : '搜索' + (next.value || name.value))
const selected = ref(new Map<string, Reference>())
const attached = computed(() => new Set(props.references.map(referenceKey)))
const { items, loading, error, reload, empty, hasMore, loadMore, loadingMore, loadMoreError } = useInfiniteFeed<ReferenceOption>({
  getKey: item => referenceKey(item.target),
  fetchPage: (page, size) => referenceOptions(props.kind, parent.value?.target, scope.value, {
    keyword: search.value || undefined, page, size
  })
})
const rows = computed(() => items.value.map(item => {
  const key = referenceKey(item.target)
  return { item, key, included: !next.value && attached.value.has(key) }
}))
function toggle(item: ReferenceOption, key: string) {
  if (next.value) path.value.push(item)
  else if (!selected.value.delete(key)) selected.value.set(key, namedReference(item.target, item.title))
}
function confirm() {
  for (const item of selected.value.values()) emit('select', item)
  visible.value = false
}
watch(keyword, (_, __, cleanup) => {
  const timer = setTimeout(() => { search.value = keyword.value.trim() }, 250)
  cleanup(() => clearTimeout(timer))
})
watch([parent, scope, search], reload, { immediate: true })
</script>

<template>
  <el-dialog v-model="visible" :title="'添加' + name" class="reference-picker" width="min(94vw, 680px)" append-to-body align-center @closed="emit('close')">
    <template v-if="!parent">
      <el-radio-group v-if="kind === 'task'" v-model="scope" aria-label="任务范围">
        <el-radio-button value="campus">校园任务</el-radio-button>
        <el-radio-button value="mine">我的任务</el-radio-button>
      </el-radio-group>
      <el-radio-group v-if="kind === 'application'" v-model="scope" aria-label="申请方向">
        <el-radio-button value="received">我收到的</el-radio-button>
        <el-radio-button value="sent">我发出的</el-radio-button>
      </el-radio-group>
    </template>
    <div class="toolbar">
      <button v-if="parent" class="back" type="button" @click="path.pop()">
        <ArrowLeft :size="17" />返回<span>{{ parent.title }}</span>
      </button>
      <el-input v-else v-model="keyword" :aria-label="placeholder" :placeholder="placeholder" clearable :prefix-icon="Search" maxlength="100" />
      <button class="layout" type="button" :aria-label="grid ? '列表视图' : '网格视图'" @click="grid = !grid">
        <List v-if="grid" :size="19" /><LayoutGrid v-else :size="19" />
      </button>
    </div>
    <p v-if="next" class="muted">先选择{{ next }}，再选择{{ name }}</p>
    <div class="results" :key="parent ? referenceKey(parent.target) : scope">
      <LoadState :loading="loading" :error="error" :empty="empty" :empty-text="'暂无相关' + (next || name)" @retry="reload">
        <div :class="{ grid }">
          <div v-for="{ item, key, included } in rows" :key="key" class="row"
            :class="{ selected: selected.has(key), included }">
            <button type="button" class="option" :disabled="included" :aria-pressed="next ? undefined : included || selected.has(key)" @click="toggle(item, key)">
              <UserAvatar v-if="item.target.type === 'user' || item.avatar" :src="item.avatar" :name="item.title" aria-hidden="true" />
              <span v-else class="icon"><component :is="referenceKinds[item.target.type].icon" :size="18" /></span>
              <span class="summary">
                <strong>{{ item.title }}</strong>
                <span v-if="item.detail">{{ item.detail }}</span>
              </span>
              <ChevronRight v-if="next" :size="17" />
              <Check v-else-if="included || selected.has(key)" class="check" :size="20" :stroke-width="3" />
            </button>
            <el-button v-if="item.children" link type="primary" @click="path.push(item)">查看 {{ item.children }} 条回复</el-button>
          </div>
        </div>
        <InfiniteFeedFooter v-if="hasMore" :count="items.length" :has-more="hasMore" :loading="loading"
          :loading-more="loadingMore" :error="loadMoreError" @load-more="loadMore" />
      </LoadState>
    </div>
    <div v-if="selected.size" class="selection">
      <span aria-live="polite">已选择 {{ selected.size }} 个</span>
      <el-button text round @click="visible = false">取消</el-button>
      <el-button type="primary" round @click="confirm">添加到聊天</el-button>
    </div>
  </el-dialog>
</template>

<style scoped>
:global(.reference-picker.el-dialog.is-align-center > .el-dialog__body) {
  display: flex;
  flex-direction: column;
  height: min(68dvh, 520px);
  padding: 0 20px;
  background: var(--color-surface);
}
:global(.reference-picker.el-dialog .el-dialog__title) { font-size: 20px; }
.el-radio-group { margin-bottom: 12px; }
.toolbar, .selection, .row, .option, .back, .layout { display: flex; align-items: center; }
.toolbar { gap: 8px; margin-bottom: 12px; }
.toolbar :deep(.el-input__wrapper) { border-radius: var(--radius-pill); padding-inline: 14px; min-height: 38px; }
.option, .back, .layout { gap: 10px; min-width: 0; background: transparent; border: none; color: var(--color-text-muted); }
.layout { justify-content: center; width: 36px; height: 36px; flex: none; border-radius: var(--radius-control); }
.back { flex: 1; white-space: nowrap; height: 38px; }
.back span { flex: 1; }
p { margin: 0 0 8px; }
.results { flex: 1; overflow: auto; overscroll-behavior: contain; margin-inline: -4px -18px; padding: 0 12px 8px 4px; }
.row { position: relative; border-radius: var(--radius-card); min-width: 0; }
.row:not(.selected) + .row:not(.selected)::before { content: ''; position: absolute; top: 0; inset-inline: 10px; border-top: 1px solid var(--color-divider); }
.option { flex: 1; text-align: left; padding: 7px 10px; min-height: 56px; line-height: 1.35; }
.icon, .check, .option > svg { flex: none; }
.icon { display: grid; place-items: center; width: 34px; height: 34px; border-radius: var(--radius-control); border: var(--card-border); color: var(--color-brand); }
.summary { flex: 1; min-width: 0; }
.summary > *, .back span { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
strong { font-weight: 500; font-size: var(--font-size-base); color: var(--color-text); }
.summary span { margin-top: 2px; font-size: var(--font-size-sm); }
.row:hover, .layout:hover { background: var(--color-surface-hover); }
.row.selected { background: var(--color-brand-soft); }
.row.included { opacity: .6; }
.check { padding: 3px; border-radius: 50%; color: var(--color-text-on-primary); background: var(--color-brand); }
.selection { padding-block: 12px 16px; gap: 4px; }
.selection .el-button { margin: 0; }
.selection span { margin-right: auto; font-size: var(--font-size-sm); color: var(--color-text-secondary); }
.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(128px, 46%), 1fr)); gap: 10px; }
.grid .row { flex-direction: column; border: var(--card-border); padding: 8px 0; }
.grid .row::before { display: none; }
.grid .option { width: 100%; flex-direction: column; text-align: center; }
.grid .summary { width: 100%; }
.grid .option > svg { position: absolute; right: 8px; top: 8px; }
</style>
