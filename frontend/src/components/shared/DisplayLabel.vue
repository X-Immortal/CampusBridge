<script setup lang="ts">
defineProps<{ value?: string; labels: Record<string, string> }>()
</script>

<template>
  <el-tag v-if="value" effect="plain">{{ labels[value] ?? value }}</el-tag>
</template>
