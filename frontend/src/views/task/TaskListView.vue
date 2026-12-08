<script setup lang="ts">
import { Plus } from '@lucide/vue'
import TaskResults from '@/components/task/TaskResults.vue'
</script>

<template>
  <section class="page-narrow stack">
    <div class="view-toolbar">
      <h1 class="section-title">任务大厅</h1>
      <router-link :to="{ name: 'task-publish' }">
        <el-button type="primary" size="small">
          <Plus :size="14" style="margin-right: 4px" aria-hidden="true" />
          发布任务
        </el-button>
      </router-link>
    </div>
    <TaskResults />
  </section>
</template>
