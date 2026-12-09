<script setup lang="ts">
import { ClipboardList, FileEdit, Handshake, Send } from '@lucide/vue'

const navItems = [
  { name: 'my-tasks', label: '我的任务', icon: ClipboardList },
  { name: 'my-fulfillments', label: '我的履约', icon: Handshake },
  { name: 'task-applications', label: '我的申请', icon: Send },
  { name: 'task-drafts', label: '草稿箱', icon: FileEdit }
] as const
</script>

<template>
  <section class="page-detail">
    <div class="workspace-layout">
      <aside class="browse-rail workspace-rail" aria-label="工作台导航">
        <nav class="side-panel-rail side-nav">
          <div class="side-nav__section">
            <h2 class="side-nav__label">工作台</h2>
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
          </div>
        </nav>
      </aside>

      <div class="browse-main stack">
        <slot />
      </div>
    </div>
  </section>
</template>

<style scoped>
@media (max-width: 860px) {
  .workspace-rail .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .workspace-rail .side-nav__label {
    width: 100%;
    margin-bottom: 2px;
  }

  .workspace-rail .side-nav__item {
    width: auto;
    padding: 6px 12px;
  }
}
</style>
