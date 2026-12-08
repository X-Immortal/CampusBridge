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
  display: inline-flex;
  flex-wrap: wrap;
  gap: 4px;
  padding: 4px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-control);
  box-shadow: var(--shadow-xs);
  width: fit-content;
}

.workspace-tab {
  padding: 6px 15px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.workspace-tab:hover {
  color: var(--color-text);
  background: var(--color-surface-hover);
}

.workspace-tab.router-link-active {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  border-color: var(--color-brand-border);
  font-weight: 700;
}
</style>
