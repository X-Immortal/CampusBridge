<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { RotateCcw, Search, SlidersHorizontal } from '@lucide/vue'
import type { Query } from '@/api/types'
import { rewardTypes, taskCategories, taskSorts, taskStatuses } from '@/constants/task'

type Filters = Omit<Query<'listMyTasks'>, 'page' | 'size'>

const props = defineProps<{ mine?: boolean }>()
const emit = defineEmits<{ search: [criteria: Filters] }>()

const campusPresets = ['仙林', '鼓楼', '浦口', '苏州']
const expanded = ref(false)

function defaults(): Filters {
  return { keyword: '', campus: '', sortBy: 'CREATED_AT_DESC' }
}

const form = reactive<Filters>(defaults())

const extraCount = computed(() => {
  let count = 0
  if (form.campus?.trim()) count++
  if (form.requiresProof !== undefined) count++
  if (props.mine && form.status) count++
  return count
})

const hasActiveFilter = computed(() => Boolean(
  form.keyword?.trim()
  || form.category
  || form.rewardType
  || extraCount.value > 0
  || form.sortBy !== 'CREATED_AT_DESC'
))

function search() {
  emit('search', {
    ...form,
    keyword: form.keyword?.trim() || undefined,
    campus: form.campus?.trim() || undefined
  })
}

function toggleCategory(value?: Filters['category']) {
  form.category = form.category === value ? undefined : value
  search()
}

function toggleReward(value?: Filters['rewardType']) {
  form.rewardType = form.rewardType === value ? undefined : value
  search()
}

function toggleCampus(campus: string) {
  form.campus = form.campus === campus ? '' : campus
  search()
}

function reset() {
  Object.assign(form, { category: undefined, rewardType: undefined, status: undefined, requiresProof: undefined }, defaults())
  search()
}
</script>

<template>
  <div class="task-filter-box">
    <div class="filter-primary-row">
      <form class="filter-search" @submit.prevent="search">
        <el-input
          v-model="form.keyword"
          clearable
          placeholder="搜索任务标题或地点，回车查询"
          @clear="search"
        >
          <template #prefix>
            <Search :size="14" aria-hidden="true" />
          </template>
        </el-input>
      </form>

      <div class="filter-controls">
        <el-select v-model="form.sortBy" style="width: 150px" aria-label="排序方式" @change="search">
          <el-option v-for="(label, value) in taskSorts" :key="value" :label="label" :value="value" />
        </el-select>

        <el-button @click="expanded = !expanded">
          <SlidersHorizontal :size="14" style="margin-right: 5px" aria-hidden="true" />
          更多筛选
          <span v-if="extraCount" class="filter-count mono">{{ extraCount }}</span>
        </el-button>

        <el-button v-if="hasActiveFilter" link @click="reset">
          <RotateCcw :size="13" style="margin-right: 4px" aria-hidden="true" />
          清空
        </el-button>
      </div>
    </div>

    <div class="filter-chips-row">
      <div class="chip-group" role="group" aria-label="按品类筛选">
        <span class="chip-group__label">品类</span>
        <button
          type="button"
          class="filter-chip"
          :class="{ 'is-active': !form.category }"
          @click="toggleCategory(undefined)"
        >
          全部
        </button>
        <button
          v-for="(label, value) in taskCategories"
          :key="value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': form.category === value }"
          @click="toggleCategory(value as Filters['category'])"
        >
          {{ label }}
        </button>
      </div>

      <div class="chip-group" role="group" aria-label="按报酬筛选">
        <span class="chip-group__label">报酬</span>
        <button
          type="button"
          class="filter-chip"
          :class="{ 'is-active': !form.rewardType }"
          @click="toggleReward(undefined)"
        >
          不限
        </button>
        <button
          v-for="(label, value) in rewardTypes"
          :key="value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': form.rewardType === value }"
          @click="toggleReward(value as Filters['rewardType'])"
        >
          {{ label }}
        </button>
      </div>
    </div>

    <div v-if="expanded" class="filter-extra-row">
      <div class="chip-group">
        <span class="chip-group__label">校区</span>
        <button
          v-for="campus in campusPresets"
          :key="campus"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': form.campus === campus }"
          @click="toggleCampus(campus)"
        >
          {{ campus }}
        </button>
        <el-input
          v-model="form.campus"
          size="small"
          clearable
          placeholder="其他校区"
          style="width: 120px"
          @keyup.enter="search"
          @clear="search"
        />
      </div>

      <div class="filter-extra-selects">
        <el-select v-model="form.requiresProof" size="small" style="width: 132px" placeholder="图片凭证" clearable @change="search">
          <el-option label="建议附图" :value="true" />
          <el-option label="无附图建议" :value="false" />
        </el-select>

        <el-select v-if="mine" v-model="form.status" size="small" style="width: 132px" placeholder="任务状态" clearable @change="search">
          <el-option v-for="(label, value) in taskStatuses" :key="value" :label="label" :value="value" />
        </el-select>
      </div>
    </div>
  </div>
</template>

<style scoped>
.task-filter-box {
  display: grid;
  gap: 12px;
}

.filter-primary-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.filter-search {
  flex: 1 1 260px;
  max-width: 420px;
}

.filter-controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.filter-count {
  margin-left: 5px;
  padding: 0 5px;
  line-height: 16px;
  font-size: 0.7rem;
  font-weight: 700;
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  border-radius: var(--radius-sm);
}

.filter-chips-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 22px;
  padding-top: 10px;
  border-top: 1px dashed var(--color-border);
}

.chip-group {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.chip-group__label {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
  margin-right: 2px;
}

.filter-chip {
  padding: 4px 10px;
  font-size: var(--font-size-xs);
  font-weight: 500;
  color: var(--color-text-secondary);
  background: var(--color-surface-elevated);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  transition: all var(--transition-fast);
}

.filter-chip:hover {
  border-color: var(--color-border-ink);
  color: var(--color-text);
  background: var(--color-surface-hover);
}

.filter-chip.is-active {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  border-color: var(--color-brand);
  font-weight: 700;
}

.filter-extra-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
}

.filter-extra-selects {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}
</style>
