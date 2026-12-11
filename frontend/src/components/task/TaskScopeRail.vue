<script setup lang="ts">
import { FileText, GraduationCap, LayoutGrid, PackageOpen } from '@lucide/vue'
import type { Query } from '@/api/types'
import { rewardTypes, taskCategories } from '@/constants/task'
import { campusPresets, type TaskFilterState } from '@/composables/task/useTaskFilters'

defineProps<{ form: TaskFilterState }>()
const emit = defineEmits<{
  category: [value: Query<'listTasks'>['category']]
  campus: [value: string | undefined]
  rewardType: [value: Query<'listTasks'>['rewardType']]
  requiresProof: [value: boolean | undefined]
}>()

const categoryIcons = {
  ERRAND: PackageOpen,
  AGENCY: FileText,
  TUTORING: GraduationCap
} as const

const categories = Object.entries(taskCategories) as [keyof typeof taskCategories, string][]
const rewards = Object.entries(rewardTypes) as [NonNullable<TaskFilterState['rewardType']>, string][]
const proofOptions: { value: boolean | undefined; label: string }[] = [
  { value: undefined, label: '不限' },
  { value: true, label: '需要附图' },
  { value: false, label: '不需要附图' }
]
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
      <div class="side-nav__section" role="group" aria-label="报酬方式">
        <h2 class="side-nav__label">报酬方式</h2>
        <div class="rail-chips">
          <button
            type="button"
            class="filter-chip"
            :class="{ 'is-active': !form.rewardType }"
            :aria-pressed="!form.rewardType"
            @click="emit('rewardType', undefined)"
          >
            不限
          </button>
          <button
            v-for="[value, label] in rewards"
            :key="value"
            type="button"
            class="filter-chip"
            :class="{ 'is-active': form.rewardType === value }"
            :aria-pressed="form.rewardType === value"
            @click="emit('rewardType', form.rewardType === value ? undefined : value)"
          >
            {{ label }}
          </button>
        </div>
      </div>

      <div class="side-nav__section" role="group" aria-label="交付凭证">
        <h2 class="side-nav__label">交付凭证</h2>
        <div class="rail-chips">
          <button
            v-for="option in proofOptions"
            :key="option.label"
            type="button"
            class="filter-chip"
            :class="{ 'is-active': form.requiresProof === option.value }"
            :aria-pressed="form.requiresProof === option.value"
            @click="emit('requiresProof', option.value)"
          >
            {{ option.label }}
          </button>
        </div>
      </div>
    </nav>
  </aside>
</template>

<style scoped>
.scope-rail {
  position: sticky;
  top: calc(var(--header-offset, 60px) + 20px);
  align-self: start;
  max-height: calc(100vh - var(--header-offset, 60px) - 36px);
  max-height: calc(100dvh - var(--header-offset, 60px) - 36px);
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: var(--color-border) transparent;
  min-width: 0;
}

.side-nav {
  gap: 18px;
}

.side-nav__section {
  display: grid;
  gap: 1px;
}

.side-nav__section:has(.rail-chips) {
  gap: 6px;
}

.rail-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding-inline: 10px;
}

.scope-rail__pad {
  width: 16px;
  flex-shrink: 0;
}

@media (max-width: 900px) {
  .scope-rail {
    position: static;
    max-height: none;
    overflow: visible;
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

  .rail-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding-inline: 10px;
}

.scope-rail__pad {
    display: none;
  }
}
</style>
