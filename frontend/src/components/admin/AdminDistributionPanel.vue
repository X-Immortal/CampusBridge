<script setup lang="ts">
import { computed } from 'vue'
import type { Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'

type Distribution = Schema<'TaskStatusCount'> | Schema<'ReportStatusCount'> | Schema<'ReportTargetCount'>

const props = defineProps<{
  header: string
  labels: Record<string, string>
  fetchData: () => Promise<Distribution[]>
}>()

const { data, loading, error, load } = useRequest<Distribution[]>()
const counts = computed(() => new Map<string, number>(data.value?.map(item => [item.code ?? '', item.count ?? 0])))
const total = computed(() => data.value?.reduce((sum, item) => sum + (item.count ?? 0), 0) ?? 0)
const entries = computed(() => {
  const merged = {
    ...Object.fromEntries((data.value ?? []).flatMap(({ code }) => code ? [[code, code]] : [])),
    ...props.labels
  }
  return Object.entries(merged).map(([code, label]) => {
    const count = counts.value.get(code) ?? 0
    const pct = total.value ? Math.round((count / total.value) * 100) : 0
    return { code, label, count, pct }
  })
})

void load(props.fetchData)
</script>

<template>
  <section class="paper-surface task-subsection">
    <header class="task-subsection__heading">
      <h2>{{ header }}</h2>
      <span class="muted tabular">共 {{ total }}</span>
    </header>
    <LoadState :loading="loading" :error="error" @retry="load(fetchData)">
      <div class="dist-list">
        <div v-for="item in entries" :key="item.code" class="dist-row">
          <div class="dist-row__meta tabular">
            <span class="dist-row__label">{{ item.label }}</span>
            <span class="dist-row__val">
              <strong>{{ item.count }}</strong>
              <span class="muted">{{ item.pct }}%</span>
            </span>
          </div>
          <div class="dist-track">
            <div class="dist-fill" :style="{ width: `${item.pct}%` }" />
          </div>
        </div>
      </div>
    </LoadState>
  </section>
</template>

<style scoped>
.dist-list {
  display: grid;
  gap: 12px;
}

.dist-row {
  display: grid;
  gap: 5px;
}

.dist-row__meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: var(--font-size-xs);
}

.dist-row__label {
  color: var(--color-text-secondary);
  font-weight: 500;
}

.dist-row__val {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.dist-row__val strong {
  color: var(--color-text);
}

.dist-track {
  height: var(--track-height);
  border-radius: var(--radius-track);
  background: var(--color-surface-muted);
  overflow: hidden;
}

.dist-fill {
  height: 100%;
  border-radius: var(--radius-track);
  background: var(--color-brand);
  transition: width 220ms ease;
}
</style>
