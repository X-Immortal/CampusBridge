<script setup lang="ts">
import { useRoute } from 'vue-router'
import { ShieldCheck } from '@lucide/vue'
import BackLink from '@/components/shared/BackLink.vue'
import TaskPublisher from '@/components/task/TaskPublisher.vue'
import { useSessionStore } from '@/stores/session'

const route = useRoute()
const session = useSessionStore()
</script>

<template>
  <section class="page-detail stack">
    <nav class="detail-crumb" aria-label="发布导航">
      <BackLink :fallback="{ name: 'home', query: { view: 'tasks' } }" label="找任务" />
      <router-link class="crumb-link" :to="{ name: 'task-drafts' }">我的草稿箱</router-link>
    </nav>

    <article v-if="!session.identity?.verified" class="paper-surface verify-gate">
      <div class="verify-gate__body">
        <ShieldCheck :size="24" class="verify-gate__icon" aria-hidden="true" />
        <div class="verify-gate__copy">
          <strong>完成校园实名认证后即可发布任务</strong>
        </div>
        <router-link :to="{ name: 'account', query: { section: 'verification', resume: route.fullPath } }">
          <el-button type="primary">前往实名认证</el-button>
        </router-link>
      </div>
    </article>

    <TaskPublisher v-else class="publish-layout" />
  </section>
</template>

<style scoped>
.publish-layout { width: min(100%, 860px); margin-inline: auto; }

.verify-gate {
  padding: 22px 24px;
}

.verify-gate__body {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
}

.verify-gate__icon {
  color: var(--color-brand);
  flex-shrink: 0;
}

.verify-gate__copy {
  flex: 1;
  display: grid;
  gap: 4px;
}
</style>
