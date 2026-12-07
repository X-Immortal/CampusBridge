<script setup lang="ts">
import { useRouter } from 'vue-router'
import { Plus } from '@lucide/vue'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'
import ContentFeed from '@/components/discovery/ContentFeed.vue'

const router = useRouter()
</script>

<template>
  <div class="stack discovery-page">
    <header class="page-head">
      <div class="page-head__titles">
        <div class="discovery-meta mono">
          <span class="status-dot" aria-hidden="true" />
          <span>校园实名互助布告栏</span>
        </div>
        <h1 class="section-title">发现校园动态</h1>
      </div>
      <div class="actions">
        <router-link v-if="router.hasRoute('task-publish')" :to="{ name: 'task-publish' }">
          <el-button type="primary">
            <Plus :size="15" class="btn-icon" aria-hidden="true" />
            发布任务
          </el-button>
        </router-link>
        <router-link v-if="router.hasRoute('tasks')" :to="{ name: 'tasks' }">
          <el-button>任务大厅</el-button>
        </router-link>
        <router-link v-if="router.hasRoute('posts')" :to="{ name: 'posts' }">
          <el-button>校园社区</el-button>
        </router-link>
      </div>
    </header>

    <RecommendationsPanel />
    <ContentFeed />
  </div>
</template>

<style scoped>
.discovery-page {
  gap: 22px;
}

.discovery-meta {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.btn-icon {
  margin-right: 4px;
}
</style>
