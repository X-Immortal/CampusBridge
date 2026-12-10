<script setup lang="ts">
import TaskResults from '@/components/task/TaskResults.vue'
</script>
<template>
  <section class="browse-page">
    <h1 class="hall-title">任务大厅</h1>
    <TaskResults />
  </section>
</template>

<style scoped>
/* 桌面端顶栏已标出所在位置，标题只留给窄屏和读屏。 */
.hall-title {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
  border: 0;
}

@media (max-width: 900px) {
  .hall-title {
    position: static;
    width: auto;
    height: auto;
    margin: 0 0 10px;
    overflow: visible;
    clip-path: none;
    white-space: normal;
    font-size: 1.4rem;
    font-weight: 750;
    letter-spacing: -0.02em;
  }
}
</style>
