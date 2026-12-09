<script setup lang="ts">
import { computed, reactive } from 'vue'
import { RotateCcw } from '@lucide/vue'
import type { Query } from '@/api/types'
import { rewardTypes, taskCategories, taskSorts, taskStatuses } from '@/constants/task'

export type TaskFilterState = Omit<Query<'listMyTasks'>, 'page' | 'size' | 'keyword' | 'sortBy'>
export type ActiveTaskFilter = { key: keyof TaskFilterState; label: string }

const props = defineProps<{ mine?: boolean }>()
const sortBy = defineModel<Query<'listMyTasks'>['sortBy']>('sortBy', { default: 'CREATED_AT_DESC' })
const emit = defineEmits<{ change: [criteria: TaskFilterState, active: ActiveTaskFilter[]] }>()

const campusPresets = ['仙林', '鼓楼', '浦口', '苏州']
const form = reactive<TaskFilterState>({})

const activeTags = computed<ActiveTaskFilter[]>(() => {
  const tags: ActiveTaskFilter[] = []
  if (form.category) tags.push({ key: 'category', label: taskCategories[form.category] })
  if (form.rewardType) tags.push({ key: 'rewardType', label: rewardTypes[form.rewardType] })
  if (form.campus) tags.push({ key: 'campus', label: form.campus })
  if (form.requiresProof !== undefined) tags.push({ key: 'requiresProof', label: form.requiresProof ? '建议附图' : '不限附图' })
  if (props.mine && form.status) tags.push({ key: 'status', label: taskStatuses[form.status] })
  return tags
})

function notify() {
  emit('change', { ...form }, activeTags.value)
}

function choose<Key extends keyof TaskFilterState>(key: Key, value: TaskFilterState[Key]) {
  form[key] = form[key] === value ? undefined : value
  notify()
}

function reset() {
  form.category = undefined
  form.rewardType = undefined
  form.campus = undefined
  form.requiresProof = undefined
  form.status = undefined
  notify()
}

defineExpose({ choose, reset })
</script>

<template>
  <section class="paper-surface task-filter-bar" aria-label="筛选与排序任务">
    <div class="task-filter-bar__top">
      <div class="segment-group task-cat-tabs" role="group" aria-label="任务品类">
        <button
          type="button"
          class="segment-btn"
          :class="{ 'is-active': !form.category }"
          :aria-pressed="!form.category"
          @click="choose('category', undefined)"
        >
          全部品类
        </button>
        <button
          v-for="(label, value) in taskCategories"
          :key="value"
          type="button"
          class="segment-btn"
          :class="{ 'is-active': form.category === value }"
          :aria-pressed="form.category === value"
          @click="choose('category', value)"
        >
          {{ label }}
        </button>
      </div>

      <div class="task-filter-bar__controls">
        <div class="sort-pills" role="group" aria-label="任务排序">
          <button
            v-for="(label, value) in taskSorts"
            :key="value"
            type="button"
            class="sort-pill"
            :class="{ 'is-active': sortBy === value }"
            :aria-pressed="sortBy === value"
            @click="sortBy = value"
          >
            {{ label }}
          </button>
        </div>

        <button v-if="activeTags.length" type="button" class="filter-reset-btn" @click="reset">
          <RotateCcw :size="13" aria-hidden="true" />
          重置
        </button>
      </div>
    </div>

    <div class="task-filter-bar__rows">
      <div class="filter-facet" role="group" aria-label="报酬方式">
        <span class="filter-facet__label">报酬</span>
        <div class="filter-facet__chips">
          <button
            v-for="(label, value) in rewardTypes"
            :key="value"
            type="button"
            class="filter-chip"
            :class="{ 'is-active': form.rewardType === value }"
            :aria-pressed="form.rewardType === value"
            @click="choose('rewardType', value)"
          >
            {{ label }}
          </button>
        </div>
      </div>

      <div class="filter-facet" role="group" aria-label="校区">
        <span class="filter-facet__label">校区</span>
        <div class="filter-facet__chips">
          <button
            v-for="campus in campusPresets"
            :key="campus"
            type="button"
            class="filter-chip"
            :class="{ 'is-active': form.campus === campus }"
            :aria-pressed="form.campus === campus"
            @click="choose('campus', campus)"
          >
            {{ campus }}
          </button>
        </div>
      </div>

      <div class="filter-facet" role="group" aria-label="交付凭证">
        <span class="filter-facet__label">凭证</span>
        <div class="filter-facet__chips">
          <button
            type="button"
            class="filter-chip"
            :class="{ 'is-active': form.requiresProof === true }"
            :aria-pressed="form.requiresProof === true"
            @click="choose('requiresProof', true)"
          >
            建议附图
          </button>
          <button
            type="button"
            class="filter-chip"
            :class="{ 'is-active': form.requiresProof === false }"
            :aria-pressed="form.requiresProof === false"
            @click="choose('requiresProof', false)"
          >
            不限附图
          </button>
        </div>
      </div>

      <div v-if="mine" class="filter-facet" role="group" aria-label="任务状态">
        <span class="filter-facet__label">状态</span>
        <div class="filter-facet__chips">
          <button
            v-for="(label, value) in taskStatuses"
            :key="value"
            type="button"
            class="filter-chip"
            :class="{ 'is-active': form.status === value }"
            :aria-pressed="form.status === value"
            @click="choose('status', value)"
          >
            {{ label }}
          </button>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.task-filter-bar {
  display: grid;
  gap: 12px;
  padding: 14px 18px;
}

.task-filter-bar__top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
}

.task-cat-tabs {
  flex-wrap: wrap;
}

.task-filter-bar__controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.sort-pills {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.sort-pill {
  padding: 5px 10px;
  border: 1px solid transparent;
  border-radius: var(--radius-control);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  font-weight: 500;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.sort-pill:hover {
  background: var(--color-surface-hover);
  color: var(--color-text);
}

.sort-pill.is-active {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  color: var(--color-brand);
  font-weight: 600;
}

.filter-reset-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 5px 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  font-weight: 500;
  transition: color var(--transition-fast), border-color var(--transition-fast), background-color var(--transition-fast);
}

.filter-reset-btn:hover {
  color: var(--color-brand);
  border-color: var(--color-brand-border);
  background: var(--color-brand-soft);
}

.task-filter-bar__rows {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 24px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
}

.filter-facet {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 8px;
}

.filter-facet__label {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
  white-space: nowrap;
}

.filter-facet__chips {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}
</style>
