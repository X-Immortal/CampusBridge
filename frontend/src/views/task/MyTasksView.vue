<script setup lang="ts">
import TaskResults from '@/components/task/TaskResults.vue'
import WorkspaceTaskNav from '@/components/task/WorkspaceTaskNav.vue'
</script>

<template>
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">我的任务</h1>
      </div>
      <router-link :to="{ name: 'task-publish' }"><el-button type="primary">发布任务</el-button></router-link>
    </header>
    <WorkspaceTaskNav />
    <TaskResults mine />
  </section>
</template>
