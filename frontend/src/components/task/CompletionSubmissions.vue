<script setup lang="ts">
import AskAgent from '@/components/agent/AskAgent.vue'
import StatusBanner from '@/components/shared/StatusBanner.vue'
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { campusTimestamp, formatDateTime } from '@/composables/presentation'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import EmptyState from '@/components/shared/EmptyState.vue'

const props = defineProps<{
  title?: string
  submissions?: Schema<'CompletionSubmissionView'>[]
  showAuthors?: boolean
  userNames?: Record<number, string>
}>()

const route = useRoute()
const expanded = ref(false)
const visible = computed(() => {
  const items = props.submissions ?? []
  return route.meta.admin || expanded.value || items.length <= 3 ? items : items.slice(0, 2)
})

function authorLabel(userId?: number) {
  if (!userId) return ''
  return props.userNames?.[userId] || `用户 #${userId}`
}
</script>

<template>
  <section :class="route.meta.admin || title ? 'paper-surface task-subsection' : 'embedded'">
    <header v-if="route.meta.admin || title" class="task-subsection__heading">
      <h2>{{ title || '提交记录' }}</h2>
      <span v-if="submissions && submissions.length > 1" class="muted tabular">共 {{ submissions.length }} 次提交</span>
    </header>

    <EmptyState v-if="!submissions?.length" text="暂无提交记录" />
    <div v-else class="submission-list">
      <article v-for="{ proof, attachments } in visible" :key="proof?.id" class="submission-item"
        :data-notice-target="proof?.id === Number(route.query.proof) || undefined">
        <div class="submission-item__meta tabular">
          <strong v-if="proof?.id === Number(route.query.proof)">这条通知对应的提交</strong>
          <template v-if="showAuthors && proof?.submitterId">
            <BrowseLink
              class="link-title"
              :to="{ name: route.meta.admin ? 'admin-user' : 'user-profile', params: { userId: proof.submitterId } }"
            >
              {{ authorLabel(proof.submitterId) }}
            </BrowseLink>
            <span class="muted">·</span>
          </template>
          <AskAgent v-if="proof && !route.meta.admin" :label="proof.description" :reference="{ type: 'proof', taskId: proof.taskId, proofId: proof.id }" />
          <span v-if="proof?.deliveryDeadline" class="muted">本轮截止 {{ formatDateTime(proof.deliveryDeadline) }}</span>
          <span class="muted">提交于 {{ formatDateTime(proof?.submittedAt) }}</span>
          <span v-if="proof?.deliveryDeadline && campusTimestamp(proof.submittedAt) > campusTimestamp(proof.deliveryDeadline)">逾期提交</span>
        </div>

        <p v-if="proof?.description" class="preserve-lines submission-item__desc">{{ proof.description }}</p>

        <div v-if="attachments?.length" class="actions">
          <BusinessImage
            v-for="image in attachments"
            :key="image.id"
            :src="image.fileUrl"
            :alt="image.fileName"
            fit="contain"
            class="business-thumbnail"
          />
        </div>

        <StatusBanner v-if="proof?.rejectedAt" tone="warning">
          <div>
            <strong>已退回 · {{ formatDateTime(proof.rejectedAt) }}</strong>
            <div v-if="proof.rejectReason" class="preserve-lines">{{ proof.rejectReason }}</div>
          </div>
        </StatusBanner>
      </article>
      <el-button
        v-if="visible.length < submissions.length"
        link type="primary" @click="expanded = true"
      >查看更早的 {{ submissions.length - visible.length }} 次提交</el-button>
    </div>
  </section>
</template>

<style scoped>
.embedded { margin-top: 14px; }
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
