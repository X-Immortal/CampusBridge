<script setup lang="ts">
import TaskResults from '@/components/task/TaskResults.vue'
</script>

<template>
  <section class="stack">
    <div class="actions">
      <h1 class="section-title">任务大厅</h1>
      <router-link :to="{ name: 'task-publish' }">
        <el-button type="primary">发布任务</el-button>
      </router-link>
    </div>
    <TaskResults />
  </section>
</template>
