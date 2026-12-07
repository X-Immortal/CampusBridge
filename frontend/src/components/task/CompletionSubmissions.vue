<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'

defineProps<{ submissions?: Schema<'CompletionSubmissionView'>[]; showAuthors?: boolean }>()
</script>

<template>
  <el-card>
    <template #header>交付凭证</template>
    <el-empty v-if="!submissions?.length" description="暂无交付凭证" />
    <div v-else class="stack">
      <article v-for="{ proof, attachments } in submissions" :key="proof?.id" class="stack">
        <small class="muted">
          <template v-if="showAuthors && proof?.submitterId">提交人 #{{ proof.submitterId }} · </template>
          提交于 {{ formatDateTime(proof?.submittedAt) }}
        </small>
        <div class="preserve-lines">{{ proof?.description }}</div>
        <div v-if="attachments?.length" class="actions">
          <BusinessImage
            v-for="image in attachments" :key="image.id" :src="image.fileUrl" :alt="image.fileName"
            class="business-thumbnail"
          />
        </div>
        <el-alert
          v-if="proof?.rejectedAt"
          type="warning"
          :title="`已退回 · ${formatDateTime(proof.rejectedAt)}`"
          :description="proof.rejectReason"
          :closable="false"
        />
      </article>
    </div>
  </el-card>
</template>
