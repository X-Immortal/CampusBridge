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
  <div class="side-panel-rail side-nav task-filter-rail" aria-label="筛选任务">
    <div class="side-nav__section">
      <div class="filter-head">
        <h2 class="side-nav__label">任务品类</h2>
        <button v-if="activeTags.length" type="button" class="filter-reset" @click="reset">
          <RotateCcw :size="12" aria-hidden="true" /> 重置
        </button>
      </div>
      <div class="filter-group" role="group" aria-label="任务品类">
        <button type="button" class="side-nav__item" :aria-pressed="!form.category" @click="choose('category', undefined)">全部品类</button>
        <button
          v-for="(label, value) in taskCategories"
          :key="value"
          type="button"
          class="side-nav__item"
          :aria-pressed="form.category === value"
          @click="choose('category', value)"
        >
          {{ label }}
        </button>
      </div>
    </div>

    <div class="side-nav__section">
      <h2 class="side-nav__label">报酬方式</h2>
      <div class="filter-group" role="group" aria-label="报酬方式">
        <button
          v-for="(label, value) in rewardTypes"
          :key="value"
          type="button"
          class="side-nav__item"
          :aria-pressed="form.rewardType === value"
          @click="choose('rewardType', value)"
        >
          {{ label }}
        </button>
      </div>
    </div>

    <div class="side-nav__section">
      <h2 class="side-nav__label">校区</h2>
      <div class="filter-group filter-group--two" role="group" aria-label="校区">
        <button
          v-for="campus in campusPresets"
          :key="campus"
          type="button"
          class="side-nav__item side-nav__item--compact"
          :aria-pressed="form.campus === campus"
          @click="choose('campus', campus)"
        >
          {{ campus }}
        </button>
      </div>
    </div>

    <div class="side-nav__section">
      <h2 class="side-nav__label">交付凭证</h2>
      <div class="filter-group" role="group" aria-label="交付凭证">
        <button type="button" class="side-nav__item" :aria-pressed="form.requiresProof === true" @click="choose('requiresProof', true)">建议附图</button>
        <button type="button" class="side-nav__item" :aria-pressed="form.requiresProof === false" @click="choose('requiresProof', false)">不限附图</button>
      </div>
    </div>

    <div v-if="mine" class="side-nav__section">
      <h2 class="side-nav__label">任务状态</h2>
      <div class="filter-group" role="group" aria-label="任务状态">
        <button
          v-for="(label, value) in taskStatuses"
          :key="value"
          type="button"
          class="side-nav__item"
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
.filter-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.filter-head .side-nav__label {
  margin-bottom: 6px;
}

.filter-reset {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 6px;
  margin-bottom: 6px;
  border: 0;
  background: transparent;
  color: var(--color-brand);
  font-size: var(--font-size-xs);
  font-weight: 600;
}

.filter-reset:hover {
  text-decoration: underline;
}

.filter-group {
  display: grid;
  gap: 2px;
}

.filter-group--two {
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px;
}

.side-nav__item--compact {
  justify-content: center;
  padding-inline: 8px;
}

@media (max-width: 860px) {
  .filter-group {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }
  .filter-group .side-nav__item {
    width: auto;
    padding: 5px 10px;
  }
}
</style>
