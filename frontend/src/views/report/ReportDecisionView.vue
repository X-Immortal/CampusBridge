<script setup lang="ts">
import { useRoute } from 'vue-router'
import ReportResult from '@/components/report/ReportResult.vue'
import BackLink from '@/components/shared/BackLink.vue'

const route = useRoute()
</script>

<template>
  <article class="decision">
    <BackLink :fallback="{ name: 'messages', query: { tab: 'notifications' } }" label="返回通知" />
    <ReportResult :key="String(route.params.reportId ?? '')" :report-id="String(route.params.reportId ?? '')" standalone />
  </article>
</template>

<style scoped>
:global(.app-main:has(> .decision)) {
  max-width: 660px;
  flex: none;
  padding: clamp(22px, 4vw, 40px);
}
.decision { display: grid; gap: 24px; overflow-wrap: anywhere; }
</style>
