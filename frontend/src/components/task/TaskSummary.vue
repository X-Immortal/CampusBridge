<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import type { Schema } from '@/api/types'
import { matchingModes, taskCategories, taskStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import TaskParticipant from './TaskParticipant.vue'
import TaskReward from './TaskReward.vue'

defineProps<{ task: Schema<'TaskListItemView'> }>()
</script>

<template>
  <el-card>
    <div class="stack">
      <header>
        <h1 class="section-title">{{ task.title }}</h1>
        <div class="actions">
          <DisplayLabel :value="task.status" :labels="taskStatuses" />
          <DisplayLabel :value="task.category" :labels="taskCategories" />
          <DisplayLabel :value="task.matchingMode" :labels="matchingModes" />
        </div>
      </header>
      <p class="preserve-lines">{{ task.description }}</p>
      <el-descriptions :column="1" border>
        <el-descriptions-item label="任务地点">{{ task.campus }} · {{ task.location }}</el-descriptions-item>
        <el-descriptions-item v-if="task.deliveryLocation" label="送达地点">{{ task.deliveryLocation }}</el-descriptions-item>
        <el-descriptions-item label="招募截止">{{ formatDateTime(task.deadline) }}</el-descriptions-item>
        <el-descriptions-item label="报酬">
          <TaskReward :type="task.rewardType" :amount="task.rewardAmount" :description="task.rewardDescription" />
          <template v-if="task.rewardDescription && task.rewardType !== 'OFFLINE'"> · {{ task.rewardDescription }}</template>
        </el-descriptions-item>
        <el-descriptions-item v-if="task.routeHint" label="路线与交付提示">
          <div class="preserve-lines">{{ task.routeHint }}</div>
        </el-descriptions-item>
        <el-descriptions-item label="交付标准">
          <div class="preserve-lines">{{ task.completionStandard }}</div>
          <small v-if="task.requiresProof" class="muted">交付时建议附图</small>
        </el-descriptions-item>
        <el-descriptions-item label="发布者">
          <TaskParticipant :user-id="task.requesterId" :name="task.requesterName" :reputation="task.requesterReputation" />
        </el-descriptions-item>
        <el-descriptions-item v-if="task.providerId" label="接单者">
          <TaskParticipant :user-id="task.providerId" :name="task.providerName" :reputation="task.providerReputation" />
        </el-descriptions-item>
      </el-descriptions>
      <slot />
    </div>
  </el-card>
</template>
