<script setup lang="ts">
import type { Schema } from '@/api/types'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import { postCategories, postStatuses } from '@/constants/community'

defineProps<{ post: Schema<'PostView'> }>()
</script>

<template>
  <el-card shadow="hover" body-class="post-card-body">
    <div class="post-card">
      <div class="post-card__main">
        <div class="actions">
          <DisplayLabel :value="post.category" :labels="postCategories" />
          <DisplayLabel :value="post.status" :labels="postStatuses" />
        </div>
        <router-link v-if="post.id" class="link-title post-card__title" :to="{ name: 'post-detail', params: { postId: post.id } }">
          {{ post.title }}
        </router-link>
        <strong v-else class="post-card__title">{{ post.title }}</strong>
        <p class="preserve-lines post-excerpt">{{ post.content }}</p>
      </div>
      <div class="post-card__footer muted mono">
        <span>{{ post.authorName || '同学' }}</span>
        <span>{{ post.replyCount ?? 0 }} 回复 · {{ post.likeCount ?? 0 }} 赞</span>
      </div>
      <slot />
    </div>
  </el-card>
</template>

<style scoped>
:deep(.post-card-body) {
  height: 100%;
}

.post-card {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 12px;
  height: 100%;
}

.post-card__main {
  display: grid;
  gap: 8px;
}

.post-card__title {
  font-size: var(--font-size-lg);
  line-height: 1.45;
}

.post-excerpt {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.post-card__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border-soft);
}
</style>
