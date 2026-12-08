<script setup lang="ts">
import { computed, reactive } from 'vue'
import { RotateCcw } from '@lucide/vue'
import type { Query } from '@/api/types'
import { rewardTypes, taskCategories, taskStatuses } from '@/constants/task'

export type TaskFilterState = Omit<Query<'listMyTasks'>, 'page' | 'size' | 'keyword' | 'sortBy'>
export type ActiveTaskFilter = { key: keyof TaskFilterState; label: string }

const props = defineProps<{ mine?: boolean }>()
const emit = defineEmits<{ change: [criteria: TaskFilterState, active: ActiveTaskFilter[]] }>()

const campusPresets = ['仙林', '鼓楼', '浦口', '苏州']
const form = reactive<TaskFilterState>({})

const activeTags = computed<ActiveTaskFilter[]>(() => {
  const tags: ActiveTaskFilter[] = []
  if (form.category) tags.push({ key: 'category', label: taskCategories[form.category] })
  if (form.rewardType) tags.push({ key: 'rewardType', label: rewardTypes[form.rewardType] })
  if (form.campus) tags.push({ key: 'campus', label: form.campus })
  if (form.requiresProof !== undefined) tags.push({ key: 'requiresProof', label: form.requiresProof ? '建议附图' : '无附图要求' })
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
  <div class="task-filter-rail" aria-label="筛选任务">
    <div class="filter-block">
      <div class="filter-block__head">
        <h2>任务品类</h2>
        <button v-if="activeTags.length" type="button" class="filter-reset" @click="reset">
          <RotateCcw :size="12" aria-hidden="true" /> 重置
        </button>
      </div>
      <div class="filter-list" role="group" aria-label="任务品类">
        <button type="button" class="filter-row" :aria-pressed="!form.category" @click="choose('category', undefined)">全部品类</button>
        <button
          v-for="(label, value) in taskCategories"
          :key="value"
          type="button"
          class="filter-row"
          :aria-pressed="form.category === value"
          @click="choose('category', value)"
        >
          {{ label }}
        </button>
      </div>
    </div>

    <div class="filter-block">
      <h2>报酬方式</h2>
      <div class="filter-list" role="group" aria-label="报酬方式">
        <button
          v-for="(label, value) in rewardTypes"
          :key="value"
          type="button"
          class="filter-row"
          :aria-pressed="form.rewardType === value"
          @click="choose('rewardType', value)"
        >
          {{ label }}
        </button>
      </div>
    </div>

    <div class="filter-block">
      <h2>校区</h2>
      <div class="filter-chips" role="group" aria-label="校区">
        <button
          v-for="campus in campusPresets"
          :key="campus"
          type="button"
          class="filter-chip"
          :aria-pressed="form.campus === campus"
          @click="choose('campus', campus)"
        >
          {{ campus }}
        </button>
      </div>
    </div>

    <div class="filter-block">
      <h2>交付凭证</h2>
      <div class="filter-chips" role="group" aria-label="交付凭证">
        <button type="button" class="filter-chip" :aria-pressed="form.requiresProof === true" @click="choose('requiresProof', true)">建议附图</button>
        <button type="button" class="filter-chip" :aria-pressed="form.requiresProof === false" @click="choose('requiresProof', false)">不限附图</button>
      </div>
    </div>

    <div v-if="mine" class="filter-block">
      <h2>任务状态</h2>
      <div class="filter-list" role="group" aria-label="任务状态">
        <button
          v-for="(label, value) in taskStatuses"
          :key="value"
          type="button"
          class="filter-row"
          :aria-pressed="form.status === value"
          @click="choose('status', value)"
        >
          {{ label }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.task-filter-rail {
  display: grid;
  gap: 18px;
}

.filter-block {
  display: grid;
  gap: 6px;
}

.filter-block__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.filter-block h2 {
  margin: 0;
  padding-inline: 10px;
  font-size: var(--font-size-xs);
  font-weight: 650;
  letter-spacing: 0.04em;
  color: var(--color-text-muted);
}

.filter-reset {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 6px;
  border: 0;
  background: transparent;
  color: var(--color-brand);
  font-size: var(--font-size-xs);
  font-weight: 600;
}

.filter-reset:hover {
  text-decoration: underline;
}

.filter-list {
  display: grid;
  gap: 2px;
}

.filter-row {
  display: flex;
  align-items: center;
  width: 100%;
  padding: 7px 10px;
  border: 0;
  border-radius: var(--radius-control);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  text-align: left;
  transition: background-color var(--transition-fast), color var(--transition-fast);
}

.filter-row:hover {
  background: var(--color-surface-hover);
  color: var(--color-text);
}

.filter-row[aria-pressed='true'] {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  font-weight: 650;
}

.filter-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding-inline: 8px;
}

.filter-chip {
  padding: 5px 11px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  font-weight: 500;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.filter-chip:hover {
  color: var(--color-brand);
  border-color: var(--color-brand-border);
}

.filter-chip[aria-pressed='true'] {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  color: var(--color-brand);
  font-weight: 650;
}

@media (max-width: 860px) {
  .task-filter-rail {
    gap: 12px;
  }
  .filter-list {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    padding-inline: 6px;
  }
  .filter-row {
    width: auto;
    padding: 5px 10px;
    border: 1px solid var(--color-border);
    background: var(--color-surface);
  }
}
</style>
