<script setup>
import BusinessImage from './BusinessImage.vue'

defineProps({
  submissions: { type: Array, required: true },
  formatTime: { type: Function, required: true }
})
</script>

<template>
  <details>
    <summary>此前的提交（{{ submissions.length }}）</summary>
    <ol>
      <li
        v-for="{ proof, attachments } in submissions"
        :key="proof.id"
      >
        <time>{{ formatTime(proof.submittedAt) }}</time>
        <p>{{ proof.description }}</p>
        <p v-if="proof.rejectReason">
          驳回原因 · {{ proof.rejectReason }}
        </p>
        <BusinessImage
          v-for="file in attachments"
          :key="file.id"
          :src="file.fileUrl"
          :alt="file.fileName"
          link-only
        />
      </li>
    </ol>
  </details>
</template>
