<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { ArrowUp, ChevronDown, SlidersHorizontal } from '@lucide/vue'
import type { Query } from '@/api/types'
import { rewardTypes, taskSorts } from '@/constants/task'
import type { TaskFilterState } from '@/composables/task/useTaskFilters'

defineProps<{ form: TaskFilterState }>()
const emit = defineEmits<{
  update: [key: keyof TaskFilterState, value: TaskFilterState[keyof TaskFilterState]]
}>()

const sortBy = defineModel<Query<'listTasks'>['sortBy']>('sortBy', { default: 'DEADLINE_ASC' })
const popoverOpen = ref(false)
const isDocked = ref(false)
const showBackTop = ref(false)

function handleScroll() {
  const y = window.scrollY
  isDocked.value = y > 44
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
</script>

<template>
  <div class="hall-toolbar" :class="{ 'is-docked': isDocked }">
    <slot />

    <div class="hall-toolbar__controls">
      <el-popover
        v-model:visible="popoverOpen"
        trigger="click"
        placement="bottom-end"
        width="min(360px, calc(100vw - 32px))"
        :show-arrow="false"
        popper-class="task-filter-popover"
      >
        <template #reference>
          <button
            type="button"
            class="quiet-control filter-trigger"
            :class="{ 'is-active': popoverOpen || form.rewardType || form.requiresProof !== undefined }"
            :aria-expanded="popoverOpen"
          >
            <SlidersHorizontal :size="14" aria-hidden="true" />
            <span>筛选</span>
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
                @click="emit('update', 'rewardType', undefined)"
              >
                不限
              </button>
              <button
                v-for="(label, value) in rewardTypes"
                :key="value"
                type="button"
                class="popover-opt"
                :class="{ 'is-active': form.rewardType === value }"
                @click="emit('update', 'rewardType', value)"
              >
                {{ label }}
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
                @click="emit('update', 'requiresProof', undefined)"
              >
                不限
              </button>
              <button
                type="button"
                class="popover-opt"
                :class="{ 'is-active': form.requiresProof === true }"
                @click="emit('update', 'requiresProof', true)"
              >
                需要附图
              </button>
              <button
                type="button"
                class="popover-opt"
                :class="{ 'is-active': form.requiresProof === false }"
                @click="emit('update', 'requiresProof', false)"
              >
                不需要附图
              </button>
            </div>
          </div>

          <div class="popover-foot">
            <el-button type="primary" size="small" @click="popoverOpen = false">完成</el-button>
          </div>
        </div>
      </el-popover>

      <el-select v-model="sortBy" size="small" aria-label="排序方式" class="sort-select">
        <el-option v-for="(label, value) in taskSorts" :key="value" :label="label" :value="value" />
      </el-select>
    </div>
  </div>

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
.hall-toolbar {
  position: sticky;
  top: var(--header-offset, 60px);
  z-index: 25;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 12px;
  min-height: 46px;
  padding: 8px 0;
  background: var(--color-surface);
  transition: box-shadow var(--transition-base);
}

.hall-toolbar.is-docked {
  box-shadow: 0 1px 0 var(--color-border-soft), 0 6px 12px -10px rgba(35, 25, 45, 0.4);
}

.hall-toolbar__controls {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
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
  width: 128px;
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
  justify-content: flex-end;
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

@media (max-width: 620px) {
  .hall-toolbar__controls {
    width: 100%;
  }

  .sort-select {
    flex: 1 1 116px;
    width: auto;
  }

  .popover-group {
    grid-template-columns: 1fr;
    gap: 6px;
  }

  .popover-group__label {
    padding-top: 0;
  }
}
</style>
