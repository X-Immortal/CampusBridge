<script setup lang="ts">
import { Plus } from '@lucide/vue'
import TaskResults from '@/components/task/TaskResults.vue'
</script>

<template>
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">任务大厅</h1>
        <p class="page-subtitle">按校区、分类与报酬方式筛选公开招募中的校园互助任务</p>
      </div>
      <router-link :to="{ name: 'task-publish' }">
        <el-button type="primary">
          <Plus :size="15" style="margin-right: 4px" aria-hidden="true" />
          发布任务
        </el-button>
      </router-link>
    </header>
    <TaskResults />
  </section>
</template>
