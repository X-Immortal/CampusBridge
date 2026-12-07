<script setup lang="ts">
import TaskResults from '@/components/task/TaskResults.vue'
import WorkspaceTaskNav from '@/components/task/WorkspaceTaskNav.vue'
</script>

<template>
  <section class="stack">
    <WorkspaceTaskNav />
    <div class="actions">
      <h1 class="section-title">我的任务</h1>
      <router-link :to="{ name: 'task-publish' }"><el-button type="primary">发布任务</el-button></router-link>
    </div>
    <TaskResults mine />
  </section>
</template>
