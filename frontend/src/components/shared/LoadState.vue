<script setup lang="ts">
import EmptyState from './EmptyState.vue'

defineProps<{ loading?: boolean; error?: string; empty?: boolean; emptyText?: string; illustrateEmpty?: boolean }>()
defineEmits<{ retry: [] }>()
</script>

<template>
  <div v-if="error" class="load-error" role="alert">
    <div class="load-error__body">
      <strong class="load-error__title">内容加载失败</strong>
      <p class="load-error__msg">{{ error }}</p>
    </div>
    <el-button size="small" type="primary" plain @click="$emit('retry')">重新加载</el-button>
  </div>
  <div v-else-if="loading" class="load-skeleton" aria-busy="true">
    <el-skeleton :rows="3" animated />
  </div>
  <div v-else-if="empty" class="load-empty">
    <EmptyState :text="emptyText ?? '暂无相关记录'" :illustrated="illustrateEmpty">
      <template #action><slot name="empty" /></template>
    </EmptyState>
  </div>
  <slot v-else />
</template>

<style scoped>
.load-error {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 18px;
  background: var(--color-danger-bg);
  border: 1px solid var(--color-danger-border);
  border-radius: var(--radius-card);
  color: var(--color-danger-text);
}

.load-error__body {
  display: grid;
  gap: 2px;
}

.load-error__title {
  font-size: var(--font-size-sm);
}

.load-error__msg {
  margin: 0;
  font-size: var(--font-size-xs);
  opacity: 0.9;
}

.load-skeleton {
  padding: 20px;
  background: var(--color-surface);
  border: 0;
  border-radius: var(--radius-card);
}

.load-empty {
  padding: 20px 16px;
  background: var(--color-surface);
  border: 0;
  border-radius: var(--radius-card);
}
</style>
