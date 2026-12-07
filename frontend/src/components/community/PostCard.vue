<script setup lang="ts">
import type { Schema } from '@/api/types'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import { postCategories, postStatuses } from '@/constants/community'

defineProps<{ post: Schema<'PostView'> }>()
</script>

<template>
  <el-card shadow="never">
    <div class="stack">
      <div class="actions">
        <router-link v-if="post.id" :to="{ name: 'post-detail', params: { postId: post.id } }"><strong>{{ post.title }}</strong></router-link>
        <DisplayLabel :value="post.category" :labels="postCategories" />
        <DisplayLabel :value="post.status" :labels="postStatuses" />
      </div>
      <span class="preserve-lines post-excerpt">{{ post.content }}</span>
      <span class="muted">{{ post.authorName }} · {{ post.replyCount ?? 0 }} 回复 · {{ post.likeCount ?? 0 }} 赞</span>
      <slot />
    </div>
  </el-card>
</template>

<style scoped>
.post-excerpt {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}
</style>
