<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { useRoute } from 'vue-router'
import { formatDateTime } from '@/composables/presentation'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import EmptyState from '@/components/shared/EmptyState.vue'

const props = defineProps<{
  images?: Schema<'Evidence'>[]
  userNames?: Record<number, string>
}>()

const route = useRoute()

function uploaderLabel(userId?: number) {
  if (!userId) return '参与者'
  return props.userNames?.[userId] || `用户 #${userId}`
}
</script>

<template>
  <section :class="route.meta.admin ? 'paper-surface task-subsection' : 'attachments'">
    <header v-if="route.meta.admin" class="task-subsection__heading">
      <h2>补充图片</h2>
      <span v-if="images?.length" class="muted tabular">共 {{ images.length }} 份材料</span>
    </header>

    <EmptyState v-if="!images?.length" text="暂无图片" />
    <div v-else class="evidence-grid">
      <article v-for="image in images" :key="image.file?.id" class="evidence-card">
        <BusinessImage :src="image.file?.fileUrl" :alt="image.file?.fileName" fit="contain" class="evidence-card__img" />
        <div class="evidence-card__meta tabular">
          <BrowseLink
            v-if="image.uploaderId"
            class="link-title"
            :to="{ name: route.meta.admin ? 'admin-user' : 'user-profile', params: { userId: image.uploaderId } }"
          >
            {{ uploaderLabel(image.uploaderId) }}
          </BrowseLink>
          <strong v-else>{{ uploaderLabel(image.uploaderId) }}</strong>
          <span class="muted">{{ formatDateTime(image.createdAt) }}</span>
        </div>
        <p v-if="image.note" class="preserve-lines evidence-card__note">{{ image.note }}</p>
      </article>
    </div>
  </section>
</template>

<style scoped>
.attachments { margin-top: 12px; }
.attachments .evidence-card { padding: 0; border: 0; }
.attachments .evidence-card__img { background: var(--color-surface-subtle); }
.attachments .evidence-card__meta .muted { font-size: inherit; }

.evidence-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 14px;
}

.evidence-card {
  display: grid;
  gap: 8px;
  padding: 12px;
  border: 1px solid var(--color-border-soft);
  border-radius: var(--radius-control);
  background: var(--color-surface);
}

.evidence-card__img {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius-sm);
  border: 1px solid var(--color-border-soft);
}

.evidence-card__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  font-size: var(--font-size-xs);
}

.evidence-card__note {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  line-height: 1.55;
}
</style>
