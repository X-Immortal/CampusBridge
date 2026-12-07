<script setup lang="ts">
import { computed } from 'vue'
import type { Schema } from '@/api/types'

const props = defineProps<{ trend: Schema<'DashboardTrend'> }>()
const series = { newUsers: '用户', newTasks: '任务', newPosts: '帖子' } as const

const rows = computed(() => props.trend.days?.map((day, index) => ({
  day,
  newUsers: props.trend.newUsers?.[index] ?? 0,
  newTasks: props.trend.newTasks?.[index] ?? 0,
  newPosts: props.trend.newPosts?.[index] ?? 0
})) ?? [])

const maximum = computed(() => Math.max(1, ...rows.value.flatMap(row => [row.newUsers, row.newTasks, row.newPosts])))
</script>

<template>
  <el-table :data="rows" row-key="day" empty-text="暂无趋势数据">
    <el-table-column prop="day" label="日期" width="80" />
    <el-table-column v-for="(label, key) in series" :key="key" :label="`新增${label}`" min-width="105">
      <template #default="{ row }">
        <el-progress :percentage="(row[key] / maximum) * 100" :format="() => String(row[key])" />
      </template>
    </el-table-column>
  </el-table>
</template>
