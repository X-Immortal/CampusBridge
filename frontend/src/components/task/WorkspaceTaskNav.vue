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
  <section class="page-detail workspace-shell stack">
    <header class="workspace-top">
      <nav class="workspace-tabs" aria-label="工作台导航">
        <router-link
          v-for="item in navItems"
          :key="item.name"
          :to="{ name: item.name }"
          class="workspace-tab"
          active-class="is-active"
        >
          <component :is="item.icon" :size="15" aria-hidden="true" />
          <span>{{ item.label }}</span>
        </router-link>
      </nav>
    </header>

    <div class="workspace-content stack">
      <slot />
    </div>
  </section>
</template>

<style scoped>
.workspace-shell {
  width: min(100%, 1140px);
}

.workspace-top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 16px;
  border-bottom: 1px solid var(--color-border);
}

.workspace-tabs {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
}

.workspace-tab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 10px 14px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: color var(--transition-fast);
}

.workspace-tab:hover {
  color: var(--color-text);
}

.workspace-tab.is-active {
  color: var(--color-brand);
  font-weight: 700;
}

.workspace-tab.is-active::after {
  content: '';
  position: absolute;
  left: 10px;
  right: 10px;
  bottom: -1px;
  height: 2px;
  background: var(--color-brand);
}

.workspace-content {
  min-width: 0;
}
</style>
