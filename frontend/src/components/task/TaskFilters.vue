<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { SlidersHorizontal, X } from '@lucide/vue'
import type { Query } from '@/api/types'
import { rewardTypes, taskCategories, taskSorts, taskStatuses } from '@/constants/task'

type Filters = Omit<Query<'listMyTasks'>, 'page' | 'size' | 'keyword'>
type ActiveTag = { key: 'category' | 'campus' | 'rewardType' | 'requiresProof' | 'status'; label: string }

const props = defineProps<{ mine?: boolean; total?: number }>()
const emit = defineEmits<{ search: [criteria: Filters] }>()
const route = useRoute()
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const campusPresets = ['仙林', '鼓楼', '浦口', '苏州']
const popoverVisible = ref(false)
const form = reactive<Filters>({ sortBy: 'CREATED_AT_DESC' })
const activeTags = computed<ActiveTag[]>(() => {
  const tags: ActiveTag[] = []
  if (form.category) tags.push({ key: 'category', label: taskCategories[form.category] })
  if (form.campus) tags.push({ key: 'campus', label: form.campus })
  if (form.rewardType) tags.push({ key: 'rewardType', label: rewardTypes[form.rewardType] })
  if (form.requiresProof !== undefined) tags.push({ key: 'requiresProof', label: form.requiresProof ? '建议附图' : '无附图要求' })
  if (props.mine && form.status) tags.push({ key: 'status', label: taskStatuses[form.status] })
  return tags
})

function search() { emit('search', { ...form }) }

function choose<Key extends ActiveTag['key']>(key: Key, value: Filters[Key]) {
  form[key] = form[key] === value ? undefined : value
  search()
}

function reset() {
  for (const { key } of activeTags.value) form[key] = undefined
  search()
}
</script>

<template>
  <div class="task-filters">
    <div class="task-filters__bar">
      <div class="task-filters__quick">
        <div class="task-filter-group" role="group" aria-label="任务品类">
          <button v-for="(label, value) in taskCategories" :key="value" type="button" :aria-pressed="form.category === value" @click="choose('category', value)">
            {{ label }}
          </button>
        </div>
        <div class="task-filter-group" role="group" aria-label="报酬方式">
          <button v-for="(label, value) in rewardTypes" :key="value" type="button" :aria-pressed="form.rewardType === value" @click="choose('rewardType', value)">
            {{ label }}
          </button>
        </div>
      </div>
      <div class="task-filters__tools">
        <el-popover v-model:visible="popoverVisible" trigger="click" placement="bottom-end" :width="320" :popper-style="{ maxWidth: 'calc(100vw - 24px)' }" :show-arrow="false">
          <template #reference>
            <button type="button" class="quiet-control" :aria-expanded="popoverVisible">
              <SlidersHorizontal :size="15" aria-hidden="true" /> 更多筛选
            </button>
          </template>
          <div class="task-filter-popover">
            <div>
              <h2>校区</h2>
              <div class="browse-tags">
                <button v-for="campus in campusPresets" :key="campus" type="button" class="quiet-control"
                  :aria-pressed="form.campus === campus" @click="choose('campus', campus)"
                >{{ campus }}</button>
              </div>
            </div>
            <div>
              <h2>交付凭证</h2>
              <div class="browse-tags">
                <button type="button" class="quiet-control" :aria-pressed="form.requiresProof === true" @click="choose('requiresProof', true)">建议附图</button>
                <button type="button" class="quiet-control" :aria-pressed="form.requiresProof === false" @click="choose('requiresProof', false)">无附图要求</button>
              </div>
            </div>
            <el-select v-if="mine" v-model="form.status" size="small" clearable placeholder="全部状态" aria-label="任务状态" @change="search">
              <el-option v-for="(label, value) in taskStatuses" :key="value" :label="label" :value="value" />
            </el-select>
            <div class="browse-tags">
              <button type="button" class="quiet-control" :disabled="!activeTags.length" @click="reset">清除条件</button>
              <button type="button" class="quiet-control" @click="popoverVisible = false">收起</button>
            </div>
          </div>
        </el-popover>
        <el-select v-model="form.sortBy" size="small" class="task-sort" aria-label="任务排序" @change="search">
          <el-option v-for="(label, value) in taskSorts" :key="value" :label="label" :value="value" />
        </el-select>
      </div>
    </div>
    <div v-if="keyword || activeTags.length" class="task-filters__selected" aria-label="已选筛选">
      <router-link v-if="keyword" class="filter-token" :aria-label="'清除搜索 ' + keyword"
        :to="{ path: route.path, query: { ...route.query, q: undefined } }"
      >{{ keyword }} <X :size="13" aria-hidden="true" /></router-link>
      <button v-for="tag in activeTags" :key="tag.key" type="button" class="filter-token" :aria-label="'移除 ' + tag.label" @click="choose(tag.key, undefined)">
        {{ tag.label }} <X :size="13" aria-hidden="true" />
      </button>
      <span v-if="total !== undefined" class="muted tabular">{{ total }} 条任务</span>
    </div>
  </div>
</template>

<style scoped>
.task-filters { display: grid; gap: 10px; margin-bottom: 16px; }
.task-filters__bar, .task-filters__quick, .task-filters__tools, .task-filters__selected, .task-filter-group {
  display: flex; align-items: center; gap: 6px;
}
.task-filters__bar { min-height: 52px; justify-content: space-between; border-bottom: 1px solid var(--color-border-soft); padding-block: 5px; }
.task-filters__quick { flex-wrap: wrap; gap: 6px 14px; }
.task-filters__tools { flex: 0 0 auto; }
.task-filter-group { flex-wrap: wrap; }
.task-filter-group + .task-filter-group { padding-inline-start: 12px; border-inline-start: 1px solid var(--color-border-soft); }
.task-filter-group button {
  min-height: 34px; padding: 4px 8px; color: var(--color-text-secondary); background: transparent;
  border: 1px solid transparent; border-radius: var(--radius-control);
}
.task-filter-group button:hover, button[aria-pressed='true'] {
  background: var(--color-brand-soft); color: var(--color-brand); border-color: var(--color-brand-border);
}
.task-sort { width: 128px; }
.task-filters__selected { flex-wrap: wrap; font-size: var(--font-size-sm); }
.task-filter-popover { display: grid; gap: 14px; }
.task-filter-popover h2 { margin: 0 0 6px; font-size: var(--font-size-sm); }
@media (max-width: 780px) {
  .task-filters__bar { align-items: flex-start; flex-wrap: wrap; gap: 6px 10px; }
}
@media (max-width: 560px) {
  .task-filter-group + .task-filter-group { padding-inline-start: 0; border: 0; }
}
</style>
