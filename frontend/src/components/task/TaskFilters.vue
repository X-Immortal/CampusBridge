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
  if (form.requiresProof !== undefined) count++
  if (props.mine && form.status) count++
  return count
})

const hasActiveFilter = computed(() => Boolean(
  form.keyword?.trim()
  || form.category
  || form.rewardType
  || form.campus?.trim()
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
          placeholder="搜索任务标题、说明或地点，回车查询"
          @clear="search"
        >
          <template #prefix>
            <Search :size="15" aria-hidden="true" />
          </template>
        </el-input>
      </form>

      <div class="filter-controls">
        <el-select v-model="form.sortBy" style="width: 152px" aria-label="排序方式" @change="search">
          <el-option v-for="(label, value) in taskSorts" :key="value" :label="label" :value="value" />
        </el-select>

        <el-button @click="expanded = !expanded">
          <SlidersHorizontal :size="14" class="btn-icon" aria-hidden="true" />
          更多筛选
          <span v-if="extraCount" class="filter-count tabular">{{ extraCount }}</span>
        </el-button>

        <el-button v-if="hasActiveFilter" link @click="reset">
          <RotateCcw :size="13" class="btn-icon" aria-hidden="true" />
          重置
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

      <div class="chip-group" role="group" aria-label="按校区筛选">
        <span class="chip-group__label">校区</span>
        <button
          type="button"
          class="filter-chip"
          :class="{ 'is-active': !form.campus }"
          @click="toggleCampus('')"
        >
          全部
        </button>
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
      <div class="filter-extra-selects">
        <el-input
          v-model="form.campus"
          size="small"
          clearable
          placeholder="自定义校区名"
          style="width: 144px"
          @keyup.enter="search"
          @clear="search"
        />

        <el-select v-model="form.requiresProof" size="small" style="width: 138px" placeholder="图片凭证要求" clearable @change="search">
          <el-option label="建议附图交付" :value="true" />
          <el-option label="无附图要求" :value="false" />
        </el-select>

        <el-select v-if="mine" v-model="form.status" size="small" style="width: 138px" placeholder="任务状态" clearable @change="search">
          <el-option v-for="(label, value) in taskStatuses" :key="value" :label="label" :value="value" />
        </el-select>
      </div>
    </div>
  </div>
</template>

<style scoped>
.task-filter-box {
  display: grid;
  gap: 14px;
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
  max-width: 440px;
}

.filter-controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.btn-icon {
  margin-right: 4px;
}

.filter-count {
  margin-left: 5px;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 0.7rem;
  font-weight: 700;
  background: var(--color-brand);
  color: #fff;
  border-radius: var(--radius-pill);
}

:root[data-style='retro'] .filter-count {
  border-radius: var(--radius-sm);
}

.filter-chips-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 24px;
  padding-top: 12px;
  border-top: 1px solid var(--color-border-soft);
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

.filter-extra-row {
  padding: 12px 14px;
  background: var(--color-surface-subtle);
  border-radius: var(--radius-control);
}

.filter-extra-selects {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
</style>
