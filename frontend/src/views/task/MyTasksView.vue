<script setup lang="ts">
import TaskResults from '@/components/task/TaskResults.vue'
import WorkspaceTaskNav from '@/components/task/WorkspaceTaskNav.vue'
</script>

<template>
  <section class="browse-page stack">
    <div class="view-toolbar">
      <h1 class="section-title">工作台</h1>
      <WorkspaceTaskNav />
    </div>
    <TaskResults mine />
  </section>
</template>
