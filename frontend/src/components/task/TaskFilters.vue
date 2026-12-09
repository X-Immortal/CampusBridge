<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowUp, ChevronDown, SlidersHorizontal } from '@lucide/vue'
import type { Query } from '@/api/types'
import { rewardTypes, taskCategories, taskSorts, taskStatuses } from '@/constants/task'

export type TaskFilterState = Omit<Query<'listMyTasks'>, 'page' | 'size' | 'keyword' | 'sortBy'>
export type ActiveTaskFilter = { key: keyof TaskFilterState; label: string }

const props = defineProps<{ mine?: boolean }>()
const sortBy = defineModel<Query<'listMyTasks'>['sortBy']>('sortBy', { default: 'CREATED_AT_DESC' })
const emit = defineEmits<{ change: [criteria: TaskFilterState, active: ActiveTaskFilter[]] }>()

const campusPresets = ['仙林', '鼓楼', '浦口', '苏州']
const route = useRoute()
const router = useRouter()
function readFilters(): TaskFilterState {
  const query = route.query
  const category = typeof query.category === 'string' && query.category in taskCategories ? query.category as TaskFilterState['category'] : undefined
  const rewardType = typeof query.rewardType === 'string' && query.rewardType in rewardTypes ? query.rewardType as TaskFilterState['rewardType'] : undefined
  const status = props.mine && typeof query.status === 'string' && query.status in taskStatuses ? query.status as TaskFilterState['status'] : undefined
  return { category, rewardType, status, campus: typeof query.campus === 'string' ? query.campus : undefined, requiresProof: query.requiresProof === 'true' ? true : query.requiresProof === 'false' ? false : undefined }
}
const form = reactive<TaskFilterState>(readFilters())
const popoverOpen = ref(false)
const isDocked = ref(false)
const showBackTop = ref(false)

function handleScroll() {
  const y = window.scrollY
  isDocked.value = y > 56
  showBackTop.value = y > 480
}

function backToTop() {
  window.scrollTo({
    top: 0,
    behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'
  })
}

onMounted(() => {
  handleScroll()
  window.addEventListener('scroll', handleScroll, { passive: true })
})

onUnmounted(() => {
  window.removeEventListener('scroll', handleScroll)
})

const secondaryTags = computed<ActiveTaskFilter[]>(() => {
  const tags: ActiveTaskFilter[] = []
  if (form.rewardType) tags.push({ key: 'rewardType', label: rewardTypes[form.rewardType] })
  if (form.campus) tags.push({ key: 'campus', label: form.campus })
  if (form.requiresProof !== undefined) tags.push({ key: 'requiresProof', label: form.requiresProof ? '建议附图' : '不限附图' })
  if (props.mine && form.status) tags.push({ key: 'status', label: taskStatuses[form.status] })
  return tags
})

const activeTags = computed<ActiveTaskFilter[]>(() => {
  const tags: ActiveTaskFilter[] = []
  if (form.category) tags.push({ key: 'category', label: taskCategories[form.category] })
  return [...tags, ...secondaryTags.value]
})

function notify() {
  void router.replace({ query: { ...route.query, category: form.category, rewardType: form.rewardType, status: form.status, campus: form.campus, requiresProof: form.requiresProof === undefined ? undefined : String(form.requiresProof) } })
}

function choose<Key extends keyof TaskFilterState>(key: Key, value: TaskFilterState[Key]) {
  form[key] = value
  notify()
}

function clearSecondary() {
  form.rewardType = undefined
  form.campus = undefined
  form.requiresProof = undefined
  form.status = undefined
  notify()
}

function reset() {
  form.category = undefined
  clearSecondary()
}

watch(() => route.query, () => {
  Object.assign(form, readFilters())
  emit('change', { ...form }, activeTags.value)
}, { immediate: true })

defineExpose({ choose, reset })
</script>

<template>
  <section
    class="task-sticky-bar"
    :class="{ 'is-docked': isDocked }"
    aria-label="筛选与排序任务"
  >
    <div class="task-sticky-bar__row">
      <div class="cat-tabs" role="group" aria-label="任务品类">
        <button
          type="button"
          class="cat-tab"
          :class="{ 'is-active': !form.category }"
          :aria-pressed="!form.category"
          @click="choose('category', undefined)"
        >
          全部
        </button>
        <button
          v-for="(label, value) in taskCategories"
          :key="value"
          type="button"
          class="cat-tab"
          :class="{ 'is-active': form.category === value }"
          :aria-pressed="form.category === value"
          @click="choose('category', value)"
        >
          {{ label }}
        </button>
      </div>

      <div class="bar-controls">
        <div class="campus-quick" role="group" aria-label="快捷校区筛选">
          <button
            v-for="campus in campusPresets"
            :key="campus"
            type="button"
            class="campus-pill"
            :class="{ 'is-active': form.campus === campus }"
            :aria-pressed="form.campus === campus"
            @click="choose('campus', campus)"
          >
            {{ campus }}
          </button>
        </div>

        <el-popover
          v-model:visible="popoverOpen"
          trigger="click"
          placement="bottom-end"
          width="min(560px, calc(100vw - 32px))"
          :show-arrow="false"
          popper-class="task-filter-popover"
        >
          <template #reference>
            <button
              type="button"
              class="quiet-control filter-trigger"
              :class="{ 'is-active': popoverOpen || secondaryTags.length > 0 }"
              :aria-expanded="popoverOpen"
            >
              <SlidersHorizontal :size="14" aria-hidden="true" />
              <span>筛选<template v-if="secondaryTags.length"> · {{ secondaryTags.length }}</template></span>
              <ChevronDown :size="13" class="filter-trigger__caret" :class="{ 'is-open': popoverOpen }" aria-hidden="true" />
            </button>
          </template>

          <div class="popover-facets">
            <div class="popover-group">
              <span class="popover-group__label">报酬方式</span>
              <div class="popover-group__opts">
                <button
                  type="button"
                  class="popover-opt"
                  :class="{ 'is-active': !form.rewardType }"
                  @click="choose('rewardType', undefined)"
                >
                  不限
                </button>
                <button
                  v-for="(label, value) in rewardTypes"
                  :key="value"
                  type="button"
                  class="popover-opt"
                  :class="{ 'is-active': form.rewardType === value }"
                  @click="choose('rewardType', value)"
                >
                  {{ label }}
                </button>
              </div>
            </div>

            <div class="popover-group">
              <span class="popover-group__label">所在校区</span>
              <div class="popover-group__opts">
                <button
                  type="button"
                  class="popover-opt"
                  :class="{ 'is-active': !form.campus }"
                  @click="choose('campus', undefined)"
                >
                  不限
                </button>
                <button
                  v-for="campus in campusPresets"
                  :key="campus"
                  type="button"
                  class="popover-opt"
                  :class="{ 'is-active': form.campus === campus }"
                  @click="choose('campus', campus)"
                >
                  {{ campus }}
                </button>
              </div>
            </div>

            <div class="popover-group">
              <span class="popover-group__label">交付凭证</span>
              <div class="popover-group__opts">
                <button
                  type="button"
                  class="popover-opt"
                  :class="{ 'is-active': form.requiresProof === undefined }"
                  @click="choose('requiresProof', undefined)"
                >
                  不限
                </button>
                <button
                  type="button"
                  class="popover-opt"
                  :class="{ 'is-active': form.requiresProof === true }"
                  @click="choose('requiresProof', true)"
                >
                  建议附图
                </button>
                <button
                  type="button"
                  class="popover-opt"
                  :class="{ 'is-active': form.requiresProof === false }"
                  @click="choose('requiresProof', false)"
                >
                  不限附图
                </button>
              </div>
            </div>

            <div v-if="mine" class="popover-group">
              <span class="popover-group__label">任务状态</span>
              <div class="popover-group__opts">
                <button
                  type="button"
                  class="popover-opt"
                  :class="{ 'is-active': !form.status }"
                  @click="choose('status', undefined)"
                >
                  不限
                </button>
                <button
                  v-for="(label, value) in taskStatuses"
                  :key="value"
                  type="button"
                  class="popover-opt"
                  :class="{ 'is-active': form.status === value }"
                  @click="choose('status', value)"
                >
                  {{ label }}
                </button>
              </div>
            </div>

            <div class="popover-foot">
              <el-button link size="small" :disabled="!secondaryTags.length" @click="clearSecondary">清除筛选</el-button>
              <el-button type="primary" size="small" @click="popoverOpen = false">完成</el-button>
            </div>
          </div>
        </el-popover>

        <el-select v-model="sortBy" size="small" aria-label="排序方式" class="sort-select">
          <el-option v-for="(label, value) in taskSorts" :key="value" :label="label" :value="value" />
        </el-select>
      </div>
    </div>
  </section>

  <button
    v-if="showBackTop"
    type="button"
    class="back-top-btn"
    aria-label="回到顶部"
    title="回到顶部"
    @click="backToTop"
  >
    <ArrowUp :size="18" aria-hidden="true" />
  </button>
</template>

<style scoped>
.task-sticky-bar {
  position: sticky;
  top: var(--header-offset, 60px);
  z-index: 25;
  margin-inline: calc(-1 * clamp(16px, 3vw, 28px));
  padding: 14px clamp(16px, 3vw, 28px);
  background: var(--color-surface);
}

.task-sticky-bar.is-docked {
  box-shadow: 0 4px 8px -6px rgba(35, 25, 45, 0.25);
}

.task-sticky-bar__row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
}

.cat-tabs {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.cat-tab {
  height: 34px;
  padding: 0 14px;
  border: 1px solid var(--color-border-soft);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.cat-tab:hover {
  border-color: var(--color-brand-border);
  color: var(--color-brand);
}

.cat-tab.is-active {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  color: var(--color-brand);
  font-weight: 700;
}

.bar-controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.campus-quick {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding-right: 4px;

  transition: opacity var(--transition-fast);
}

.campus-pill {
  height: 30px;
  padding: 0 10px;
  border: 1px solid transparent;
  border-radius: var(--radius-control);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  font-weight: 500;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.campus-pill:hover {
  background: var(--color-surface);
  color: var(--color-text);
}

.campus-pill.is-active {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  color: var(--color-brand);
  font-weight: 600;
}

.filter-trigger {
  height: 32px;
  min-height: 32px;
  padding: 0 11px;
  font-size: var(--font-size-xs);
  font-weight: 600;
}

.filter-trigger.is-active {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  color: var(--color-brand);
}

.filter-trigger__caret {
  transition: transform var(--transition-fast);
}

.filter-trigger__caret.is-open {
  transform: rotate(180deg);
}

.sort-select {
  width: 126px;
}

.popover-facets {
  display: grid;
  gap: 12px;
  padding: 4px 2px;
}

.popover-group {
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr);
  align-items: start;
  gap: 10px;
}

.popover-group + .popover-group {
  padding-top: 12px;
  border-top: 1px solid var(--color-border-soft);
}

.popover-group__label {
  padding-top: 5px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-muted);
}

.popover-group__opts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.popover-opt {
  height: 30px;
  padding: 0 11px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  font-weight: 500;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.popover-opt:hover {
  border-color: var(--color-brand-border);
  color: var(--color-brand);
}

.popover-opt.is-active {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  color: var(--color-brand);
  font-weight: 600;
}

.popover-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
}

.back-top-btn {
  position: fixed;
  right: max(20px, env(safe-area-inset-right));
  bottom: max(24px, env(safe-area-inset-bottom));
  z-index: 30;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border: var(--card-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  color: var(--color-brand);
  box-shadow: var(--shadow-card);
  transition: background-color var(--transition-fast), color var(--transition-fast), transform var(--transition-fast);
}

.back-top-btn:hover {
  background: var(--color-brand-soft);
  transform: translateY(-1px);
}

@media (max-width: 900px) {
  .campus-quick {
    display: none;
  }
}

@media (max-width: 560px) {
  .popover-group {
    grid-template-columns: 1fr;
    gap: 6px;
  }
  .popover-group__label {
    padding-top: 0;
  }
}
</style>
