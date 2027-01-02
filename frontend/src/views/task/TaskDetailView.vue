<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import TaskDetail from '@/components/task/TaskDetail.vue'

const route = useRoute()
const taskId = computed(() => String(route.params.taskId ?? ''))
</script>

<template>
  <TaskDetail :key="taskId" :task-id="taskId" />
</template>
