<script setup lang="ts">
import { ref } from 'vue'
import { Ellipsis } from '@lucide/vue'
import ReportButton from '@/components/report/ReportButton.vue'

defineProps<{ label: string; taskId?: string; taskTitle?: string; userId?: string; userName?: string | null; userLabel?: string }>()
const userReport = ref<InstanceType<typeof ReportButton>>()
const taskReport = ref<InstanceType<typeof ReportButton>>()
</script>

<template>
  <el-dropdown trigger="click" placement="bottom-end">
    <el-button text circle :icon="Ellipsis" :aria-label="label" :data-tip="label" />
    <template #dropdown>
      <el-dropdown-menu>
        <slot />
        <el-dropdown-item v-if="userId" @click="userReport?.open()">{{ userLabel || '举报对方' }}</el-dropdown-item>
        <el-dropdown-item v-if="taskId" @click="taskReport?.open()">举报任务</el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
  <ReportButton v-if="userId" ref="userReport" hide-trigger target-type="USER" :target-id="userId" :summary="userName" />
  <ReportButton v-if="taskId" ref="taskReport" hide-trigger target-type="TASK" :target-id="taskId" :summary="taskTitle" />
</template>
