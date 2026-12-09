<script setup lang="ts">
import { ClipboardList, FileEdit, Handshake, Send } from '@lucide/vue'

const navItems = [
  { name: 'my-fulfillments', label: '任务进展', icon: Handshake },
  { name: 'my-tasks', label: '发布与接单记录', icon: ClipboardList },
  { name: 'task-applications', label: '接单申请', icon: Send },
  { name: 'task-drafts', label: '草稿箱', icon: FileEdit }
] as const
</script>

<template>
  <section class="page-detail workspace-layout">
    <aside class="browse-rail workspace-rail" aria-label="我的任务导航">
      <div class="side-panel-rail side-nav">
        <nav class="side-nav__section" aria-label="任务管理分类">
          <router-link
            v-for="item in navItems"
            :key="item.name"
            :to="{ name: item.name }"
            class="side-nav__item"
            active-class="is-active"
          >
            <component :is="item.icon" :size="16" aria-hidden="true" />
            <span>{{ item.label }}</span>
          </router-link>
        </nav>
      </div>
    </aside>

    <div class="workspace-content stack">
      <slot />
    </div>
  </section>
</template>

<style scoped>
.workspace-content {
  min-width: 0;
}

@media (max-width: 860px) {
  .workspace-rail .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .workspace-rail .side-nav__item {
    width: auto;
    padding: 6px 12px;
  }
}
</style>
