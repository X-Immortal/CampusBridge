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
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  width: fit-content;
}

:root[data-style='retro'] .workspace-nav {
  border: 1.5px solid var(--color-border-ink);
  box-shadow: var(--shadow-xs);
}

.workspace-tab {
  padding: 7px 16px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  transition: background-color var(--transition-fast), color var(--transition-fast),
    box-shadow var(--transition-fast), border-color var(--transition-fast);
}

.workspace-tab:hover {
  color: var(--color-text);
}

.workspace-tab.router-link-active {
  background: var(--color-surface);
  color: var(--color-brand);
  font-weight: 600;
  box-shadow: var(--shadow-xs);
}

:root[data-style='retro'] .workspace-tab.router-link-active {
  border-color: var(--color-border-ink);
}
</style>
