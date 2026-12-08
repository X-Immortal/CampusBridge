<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { Search, SlidersHorizontal, X } from '@lucide/vue'
import type { Query } from '@/api/types'
import { rewardTypes, taskCategories, taskSorts, taskStatuses } from '@/constants/task'

type Filters = Omit<Query<'listMyTasks'>, 'page' | 'size'>

const props = defineProps<{ mine?: boolean; total?: number }>()
const emit = defineEmits<{ search: [criteria: Filters] }>()

const campusPresets = ['仙林', '鼓楼', '浦口', '苏州']
const popoverVisible = ref(false)

function defaults(): Filters {
  return { keyword: '', campus: '', sortBy: 'CREATED_AT_DESC' }
}

const form = reactive<Filters>(defaults())

type ActiveTag = { key: 'category' | 'campus' | 'rewardType' | 'requiresProof' | 'status'; label: string }

const activeTags = computed<ActiveTag[]>(() => {
  const tags: ActiveTag[] = []
  if (form.category) tags.push({ key: 'category', label: taskCategories[form.category] })
  if (form.campus?.trim()) tags.push({ key: 'campus', label: `${form.campus.trim()}校区` })
  if (form.rewardType) tags.push({ key: 'rewardType', label: rewardTypes[form.rewardType] })
  if (form.requiresProof === true) tags.push({ key: 'requiresProof', label: '建议附图' })
  else if (form.requiresProof === false) tags.push({ key: 'requiresProof', label: '无附图要求' })
  if (props.mine && form.status) tags.push({ key: 'status', label: taskStatuses[form.status] })
  return tags
})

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

function toggleProof(val?: boolean) {
  form.requiresProof = form.requiresProof === val ? undefined : val
  search()
}

function removeTag(key: ActiveTag['key']) {
  if (key === 'campus') form.campus = ''
  else form[key] = undefined
  search()
}

function resetRefinements() {
  Object.assign(form, { category: undefined, rewardType: undefined, status: undefined, requiresProof: undefined, campus: '' })
  search()
}
</script>

<template>
  <div class="task-toolbar-wrap">
    <div class="paper-list__head task-toolbar">
      <div class="task-toolbar__left">
        <form class="task-search" @submit.prevent="search">
          <el-input
            v-model="form.keyword"
            size="small"
            clearable
            placeholder="搜索标题、说明或地点，回车查询"
            @clear="search"
          >
            <template #prefix>
              <Search :size="14" aria-hidden="true" />
            </template>
          </el-input>
        </form>

        <el-popover
          v-model:visible="popoverVisible"
          trigger="click"
          placement="bottom-start"
          :width="460"
          :show-arrow="false"
        >
          <template #reference>
            <el-button size="small" :class="{ 'is-filter-active': activeTags.length > 0 }">
              <SlidersHorizontal :size="13" class="btn-icon" aria-hidden="true" />
              筛选
              <span v-if="activeTags.length" class="filter-count tabular">{{ activeTags.length }}</span>
            </el-button>
          </template>

          <div class="filter-popover">
            <div class="filter-row">
              <span class="filter-row__label">品类</span>
              <div class="filter-row__opts">
                <button type="button" class="filter-chip" :class="{ 'is-active': !form.category }" @click="toggleCategory(undefined)">不限</button>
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
            </div>

            <div class="filter-row">
              <span class="filter-row__label">校区</span>
              <div class="filter-row__opts">
                <button type="button" class="filter-chip" :class="{ 'is-active': !form.campus }" @click="form.campus = ''; search()">不限</button>
                <button
                  v-for="preset in campusPresets"
                  :key="preset"
                  type="button"
                  class="filter-chip"
                  :class="{ 'is-active': form.campus === preset }"
                  @click="toggleCampus(preset)"
                >
                  {{ preset }}
                </button>
              </div>
            </div>

            <div class="filter-row">
              <span class="filter-row__label">报酬</span>
              <div class="filter-row__opts">
                <button type="button" class="filter-chip" :class="{ 'is-active': !form.rewardType }" @click="toggleReward(undefined)">不限</button>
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

            <div class="filter-row">
              <span class="filter-row__label">凭证</span>
              <div class="filter-row__opts">
                <button type="button" class="filter-chip" :class="{ 'is-active': form.requiresProof === undefined }" @click="toggleProof(undefined)">不限</button>
                <button type="button" class="filter-chip" :class="{ 'is-active': form.requiresProof === true }" @click="toggleProof(true)">建议附图</button>
                <button type="button" class="filter-chip" :class="{ 'is-active': form.requiresProof === false }" @click="toggleProof(false)">无要求</button>
              </div>
            </div>

            <div v-if="props.mine" class="filter-row">
              <span class="filter-row__label">状态</span>
              <el-select v-model="form.status" size="small" clearable placeholder="全部状态" style="width: 180px" @change="search">
                <el-option v-for="(label, value) in taskStatuses" :key="value" :label="label" :value="value" />
              </el-select>
            </div>

            <div class="filter-popover__foot">
              <el-button link size="small" :disabled="!activeTags.length" @click="resetRefinements">清除筛选</el-button>
              <el-button link type="primary" size="small" @click="popoverVisible = false">完成</el-button>
            </div>
          </div>
        </el-popover>
      </div>

      <div class="task-toolbar__right">
        <span v-if="props.total !== undefined" class="toolbar-total tabular">共 {{ props.total }} 条</span>
        <el-select v-model="form.sortBy" size="small" style="width: 136px" aria-label="排序方式" @change="search">
          <el-option v-for="(label, value) in taskSorts" :key="value" :label="label" :value="value" />
        </el-select>
      </div>
    </div>

    <div v-if="activeTags.length" class="active-filter-strip" aria-label="已选筛选">
      <button
        v-for="tag in activeTags"
        :key="tag.key"
        type="button"
        class="active-tag"
        @click="removeTag(tag.key)"
      >
        <span>{{ tag.label }}</span>
        <X :size="12" aria-hidden="true" />
      </button>
      <el-button link size="small" @click="resetRefinements">清空</el-button>
    </div>
  </div>
</template>

<style scoped>
.task-toolbar {
  gap: 10px 12px;
}

.task-toolbar__left,
.task-toolbar__right {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 10px;
}

.task-toolbar__left {
  flex: 1 1 280px;
}

.task-search {
  flex: 1 1 220px;
  max-width: 340px;
}

.btn-icon {
  margin-right: 4px;
}

.filter-count {
  margin-left: 5px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 0.68rem;
  font-weight: 700;
  background: var(--color-brand);
  color: #fff;
  border-radius: var(--radius-pill);
}

:root[data-style='retro'] .filter-count {
  border-radius: var(--radius-xs);
}

.toolbar-total {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.filter-popover {
  display: grid;
  gap: 12px;
  padding: 4px 2px;
}

.filter-row {
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr);
  align-items: center;
  gap: 10px;
}

.filter-row__label {
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.filter-row__opts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.filter-popover__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 8px;
  border-top: 1px solid var(--color-border-soft);
}

.active-filter-strip {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  padding: 8px 18px;
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-border-soft);
}

.active-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 8px;
  font-size: var(--font-size-xs);
  color: var(--color-brand);
  background: var(--color-brand-soft);
  border: 1px solid var(--color-brand-border);
  border-radius: var(--radius-sm);
}

.active-tag:hover {
  border-color: var(--color-brand);
}
</style>
