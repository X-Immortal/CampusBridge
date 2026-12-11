<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { ArrowUp } from '@lucide/vue'
import type { Query } from '@/api/types'
import { taskSorts } from '@/constants/task'

const sortBy = defineModel<Query<'listTasks'>['sortBy']>('sortBy', { default: 'DEADLINE_ASC' })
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
      <el-select v-model="sortBy" size="small" aria-label="排序方式" class="sort-select control-select">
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

.sort-select {
  width: 128px;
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
}
</style>
