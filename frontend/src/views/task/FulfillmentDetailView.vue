<script setup lang="ts">
import { useRoute } from 'vue-router'
import TaskPage from '@/components/task/TaskPage.vue'
import FulfillmentPanel from '@/components/task/FulfillmentPanel.vue'

const route = useRoute()
</script>

<template>
  <TaskPage title="本次协作" :fallback="{ name: 'my-tasks' }" back-label="我的任务">
    <FulfillmentPanel :key="String(route.params.fulfillmentId)" :id="Number(route.params.fulfillmentId)" class="task-article" />
  </TaskPage>
</template>
