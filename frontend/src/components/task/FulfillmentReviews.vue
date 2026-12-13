<script setup lang="ts">
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { fulfillmentRoles } from '@/constants/task'

defineProps<{ items: Schema<'ReviewView'>[] }>()
</script>

<template>
  <section class="review-list">
    <h2>双方评价</h2>
    <article v-for="review in items" :key="review.id" class="review-item">
      <div class="review-item__head">
        <div class="actions">
          <strong v-if="review.revieweeRole">对{{ fulfillmentRoles[review.revieweeRole] }}的评价</strong>
          <el-rate :model-value="review.rating ?? 0" disabled show-score />
        </div>
        <time v-if="review.createdAt" :datetime="review.createdAt" class="muted tabular">{{ formatDateTime(review.createdAt) }}</time>
      </div>
      <p v-if="review.comment" class="preserve-lines review-item__comment">{{ review.comment }}</p>
    </article>
  </section>
</template>

<style scoped>
.review-list {
  display: grid;
}

.review-item {
  display: grid;
  gap: 8px;
  padding: 12px 0;
}

h2 { margin: 0; font-size: 16px; }

.review-item:last-child {
  padding-bottom: 0;
}

.review-item + .review-item {
  border-top: 1px solid var(--color-border-soft);
}

.review-item__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.review-item__comment {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.65;
  color: var(--color-text);
}
</style>
