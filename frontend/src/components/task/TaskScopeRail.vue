<script setup lang="ts">
import { FileText, GraduationCap, LayoutGrid, PackageOpen } from '@lucide/vue'
import type { Query } from '@/api/types'
import { taskCategories } from '@/constants/task'
import { campusPresets, type TaskFilterState } from '@/composables/task/useTaskFilters'

defineProps<{ form: TaskFilterState }>()
const emit = defineEmits<{
  category: [value: Query<'listTasks'>['category']]
  campus: [value: string | undefined]
}>()

const categoryIcons = {
  ERRAND: PackageOpen,
  AGENCY: FileText,
  TUTORING: GraduationCap
} as const

const categories = Object.entries(taskCategories) as [keyof typeof taskCategories, string][]
</script>

<template>
  <aside class="scope-rail" aria-label="任务范围">
    <nav class="side-nav">
      <div class="side-nav__section" role="group" aria-label="任务品类">
        <h2 class="side-nav__label">品类</h2>
        <button
          type="button"
          class="side-nav__item"
          :aria-pressed="!form.category"
          @click="emit('category', undefined)"
        >
          <LayoutGrid :size="16" aria-hidden="true" />
          <span>全部任务</span>
        </button>
        <button
          v-for="[value, label] in categories"
          :key="value"
          type="button"
          class="side-nav__item"
          :aria-pressed="form.category === value"
          @click="emit('category', form.category === value ? undefined : value)"
        >
          <component :is="categoryIcons[value]" :size="16" aria-hidden="true" />
          <span>{{ label }}</span>
        </button>
      </div>

      <div class="side-nav__section" role="group" aria-label="所在校区">
        <h2 class="side-nav__label">校区</h2>
        <button
          type="button"
          class="side-nav__item"
          :aria-pressed="!form.campus"
          @click="emit('campus', undefined)"
        >
          <span class="scope-rail__pad" aria-hidden="true" />
          <span>全部校区</span>
        </button>
        <button
          v-for="campus in campusPresets"
          :key="campus"
          type="button"
          class="side-nav__item"
          :aria-pressed="form.campus === campus"
          @click="emit('campus', form.campus === campus ? undefined : campus)"
        >
          <span class="scope-rail__pad" aria-hidden="true" />
          <span>{{ campus }}</span>
        </button>
      </div>
    </nav>
  </aside>
</template>

<style scoped>
.scope-rail {
  position: sticky;
  top: calc(var(--header-offset, 60px) + 20px);
  align-self: start;
  min-width: 0;
}

.side-nav {
  gap: 18px;
}

.side-nav__section {
  display: grid;
  gap: 1px;
}

.scope-rail__pad {
  width: 16px;
  flex-shrink: 0;
}

@media (max-width: 900px) {
  .scope-rail {
    position: static;
  }

  .side-nav {
    display: grid;
    gap: 6px;
  }

  .side-nav__section {
    display: flex;
    flex-wrap: nowrap;
    gap: 6px;
    overflow-x: auto;
    scrollbar-width: none;
    padding-bottom: 2px;
    mask-image: linear-gradient(to right, #000 calc(100% - 24px), transparent);
  }

  .side-nav__section::-webkit-scrollbar {
    display: none;
  }

  .side-nav__label {
    display: none;
  }

  .side-nav__item {
    width: auto;
    flex-shrink: 0;
    padding: 6px 12px;
    font-size: var(--font-size-sm);
  }

  .scope-rail__pad {
    display: none;
  }
}
</style>
