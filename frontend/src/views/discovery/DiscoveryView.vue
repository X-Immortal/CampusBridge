<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ArrowRight, Plus } from '@lucide/vue'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'
import ContentFeed from '@/components/discovery/ContentFeed.vue'

const router = useRouter()
</script>

<template>
  <div class="discovery-layout">
    <section class="discovery-main">
      <ContentFeed />
    </section>

    <aside class="discovery-rail" aria-label="快捷入口与精选榜单">
      <el-card class="quick-desk">
        <div class="quick-desk__head">
          <span class="status-dot" aria-hidden="true" />
          <span class="mono quick-desk__eyebrow">校园实名互助布告栏</span>
        </div>
        <p class="quick-desk__copy">发布跑腿代办、学习辅导或闲置交流，同校同学直接对接。</p>
        <div class="quick-desk__actions">
          <router-link v-if="router.hasRoute('task-publish')" :to="{ name: 'task-publish' }" class="quick-desk__full">
            <el-button type="primary" class="quick-desk__full">
              <Plus :size="15" style="margin-right: 4px" aria-hidden="true" />
              发布互助任务
            </el-button>
          </router-link>
          <div class="quick-desk__pair">
            <router-link v-if="router.hasRoute('tasks')" :to="{ name: 'tasks' }" class="quick-desk__link">
              <span>任务大厅</span>
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
            <router-link v-if="router.hasRoute('posts')" :to="{ name: 'posts' }" class="quick-desk__link">
              <span>校园社区</span>
              <ArrowRight :size="13" aria-hidden="true" />
            </router-link>
          </div>
        </div>
      </el-card>

      <RecommendationsPanel />
    </aside>
  </div>
</template>

<style scoped>
.discovery-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 20px;
  align-items: start;
}

.discovery-main {
  min-width: 0;
}

.discovery-rail {
  position: sticky;
  top: 78px;
  display: grid;
  gap: 16px;
}

.quick-desk__head {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  margin-bottom: 8px;
}

.quick-desk__eyebrow {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.quick-desk__copy {
  margin: 0 0 14px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.55;
}

.quick-desk__actions {
  display: grid;
  gap: 10px;
}

.quick-desk__full {
  width: 100%;
}

.quick-desk__pair {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}

.quick-desk__link {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 10px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text);
  background: var(--color-surface-elevated);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  transition: border-color var(--transition-fast), background-color var(--transition-fast);
}

.quick-desk__link:hover {
  border-color: var(--color-border-ink);
  background: var(--color-surface-hover);
  color: var(--color-brand);
}

@media (max-width: 920px) {
  .discovery-layout {
    grid-template-columns: 1fr;
  }

  .discovery-rail {
    position: static;
  }
}
</style>
