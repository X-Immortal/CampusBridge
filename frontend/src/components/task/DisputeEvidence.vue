<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'

defineProps<{ images?: Schema<'Evidence'>[] }>()
</script>

<template>
  <el-card>
    <template #header>图片举证</template>
    <el-empty v-if="!images?.length" description="暂无图片举证" />
    <div v-else class="card-grid">
      <article v-for="image in images" :key="image.file?.id" class="stack">
        <BusinessImage :src="image.file?.fileUrl" :alt="image.file?.fileName" class="business-thumbnail" />
        <small class="muted">用户 {{ image.uploaderId }} · {{ formatDateTime(image.createdAt) }}</small>
        <div v-if="image.note" class="preserve-lines">{{ image.note }}</div>
      </article>
    </div>
  </el-card>
</template>
