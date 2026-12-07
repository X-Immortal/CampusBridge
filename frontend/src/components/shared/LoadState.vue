<script setup lang="ts">
defineProps<{ loading?: boolean; error?: string; empty?: boolean; emptyText?: string }>()
defineEmits<{ retry: [] }>()
</script>

<template>
  <el-alert v-if="error" type="error" :title="error" :closable="false" show-icon>
    <el-button link type="primary" @click="$emit('retry')">重试</el-button>
  </el-alert>
  <el-skeleton v-else-if="loading" :rows="3" animated />
  <el-empty v-else-if="empty" :description="emptyText ?? '暂无记录'" />
  <slot v-else />
</template>
