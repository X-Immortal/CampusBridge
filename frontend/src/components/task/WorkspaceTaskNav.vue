<template>
  <nav class="workspace-nav" aria-label="任务工作台">
    <router-link class="workspace-tab" :to="{ name: 'my-tasks' }">我的任务</router-link>
    <router-link class="workspace-tab" :to="{ name: 'task-drafts' }">草稿箱</router-link>
    <router-link class="workspace-tab" :to="{ name: 'task-applications' }">我的申请</router-link>
    <router-link class="workspace-tab" :to="{ name: 'my-fulfillments' }">我的履约</router-link>
  </nav>
</template>

<style scoped>
.workspace-nav {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 6px;
  background: var(--color-surface-subtle);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-sm);
}

.workspace-tab {
  padding: 6px 14px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.workspace-tab:hover {
  background: var(--color-surface);
  color: var(--color-text);
}

.workspace-tab.router-link-active {
  background: var(--color-surface);
  color: var(--color-brand);
  font-weight: 700;
  border-color: var(--color-border-ink);
  box-shadow: 2px 2px 0 rgba(61, 54, 45, 0.18);
}
</style>
