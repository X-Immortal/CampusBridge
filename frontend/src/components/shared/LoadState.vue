<script setup lang="ts">
import ContentSkeleton, { type SkeletonLayout } from './ContentSkeleton.vue'
import EmptyState, { type EmptyIllustration } from './EmptyState.vue'
import StatusBanner from './StatusBanner.vue'

defineProps<{
  loading?: boolean
  skeleton?: SkeletonLayout
  error?: string
  empty?: boolean
  emptyText?: string
  illustration?: EmptyIllustration
}>()
defineEmits<{ retry: [] }>()
</script>

<template>
  <StatusBanner v-if="error" class="load-error" tone="danger" :text="error">
    <el-button link @click="$emit('retry')">重新加载</el-button>
  </StatusBanner>
  <ContentSkeleton v-else-if="loading" :layout="skeleton" />
  <div v-else-if="empty" class="load-empty">
    <EmptyState :text="emptyText ?? '暂无相关记录'" :illustration="illustration">
      <template #action><slot name="empty" /></template>
    </EmptyState>
  </div>
  <slot v-else />
</template>

<style scoped>
.load-empty { padding: 20px 16px; }
</style>
