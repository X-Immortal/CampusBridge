<script setup lang="ts">
import { useRouter } from 'vue-router'
import { formatDateTime } from '@/composables/presentation'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import EmptyState from '@/components/shared/EmptyState.vue'

const props = defineProps<{
  submissions?: Schema<'CompletionSubmissionView'>[]
  showAuthors?: boolean
  userNames?: Record<number, string>
}>()

const router = useRouter()

function authorLabel(userId?: number) {
  if (!userId) return ''
  return props.userNames?.[userId] || `用户 #${userId}`
}
</script>

<template>
  <section class="paper-surface task-subsection">
    <header class="task-subsection__heading">
      <h2>交付凭证</h2>
      <span v-if="submissions?.length" class="muted tabular">共 {{ submissions.length }} 次提交</span>
    </header>

    <EmptyState v-if="!submissions?.length" text="暂无交付凭证" />
    <div v-else class="submission-list">
      <article v-for="{ proof, attachments } in submissions" :key="proof?.id" class="submission-item">
        <div class="submission-item__meta tabular">
          <template v-if="showAuthors && proof?.submitterId">
            <router-link
              v-if="router.hasRoute('user-profile')"
              class="link-title"
              :to="{ name: 'user-profile', params: { userId: proof.submitterId } }"
            >
              {{ authorLabel(proof.submitterId) }}
            </router-link>
            <strong v-else>{{ authorLabel(proof.submitterId) }}</strong>
            <span class="muted">·</span>
          </template>
          <span class="muted">提交于 {{ formatDateTime(proof?.submittedAt) }}</span>
        </div>

        <p v-if="proof?.description" class="preserve-lines submission-item__desc">{{ proof.description }}</p>

        <div v-if="attachments?.length" class="actions">
          <BusinessImage
            v-for="image in attachments"
            :key="image.id"
            :src="image.fileUrl"
            :alt="image.fileName"
            class="business-thumbnail"
          />
        </div>

        <div v-if="proof?.rejectedAt" class="status-banner status-banner--warning">
          <div>
            <strong>已退回 · {{ formatDateTime(proof.rejectedAt) }}</strong>
            <div v-if="proof.rejectReason" class="preserve-lines">{{ proof.rejectReason }}</div>
          </div>
        </div>
      </article>
    </div>
  </section>
</template>

<style scoped>
.submission-list {
  display: grid;
}

.submission-item {
  display: grid;
  gap: 10px;
  padding: 14px 0;
}

.submission-item:first-child {
  padding-top: 0;
}

.submission-item:last-child {
  padding-bottom: 0;
}

.submission-item + .submission-item {
  border-top: 1px solid var(--color-border-soft);
}

.submission-item__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
}

.submission-item__desc {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.65;
  color: var(--color-text);
}
</style>
