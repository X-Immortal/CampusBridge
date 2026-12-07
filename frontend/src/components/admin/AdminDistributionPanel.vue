<script setup lang="ts">
import { computed } from 'vue'
import type { Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'

const props = defineProps<{
  header: string
  labels: Record<string, string>
  fetchData: () => Promise<Schema<'DashboardDistributionItem'>[]>
}>()

const { data, loading, error, load } = useRequest<Schema<'DashboardDistributionItem'>[]>()
const counts = computed(() => new Map(data.value?.map(item => [item.code, item.count])))
const total = computed(() => data.value?.reduce((sum, item) => sum + (item.count ?? 0), 0) ?? 0)
const labels = computed(() => ({
  ...Object.fromEntries((data.value ?? []).flatMap(({ code }) => code ? [[code, code]] : [])),
  ...props.labels
}))

void load(props.fetchData)
</script>

<template>
  <el-card :header="header">
    <LoadState :loading="loading" :error="error" @retry="load(fetchData)">
      <div class="stack">
        <div v-for="(label, code) in labels" :key="code">
          {{ label }}
          <el-progress
            :percentage="total ? ((counts.get(code) ?? 0) / total) * 100 : 0"
            :format="() => String(counts.get(code) ?? 0)"
          />
        </div>
        <span class="muted">合计 {{ total }}</span>
      </div>
    </LoadState>
  </el-card>
</template>
