<script setup lang="ts">
import { watch } from 'vue'
import { getMyContentReview, type ReviewTarget } from '@/api/contentReview'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'

const props = defineProps<{ type: ReviewTarget; id: number }>()
const { data, error, load } = useRequest<Result<'getMyContentReview'>>()

function reload() {
  data.value = undefined
  return load(() => getMyContentReview(props.type, props.id))
}

watch(() => [props.type, props.id], reload, { immediate: true })
</script>

<template>
  <p v-if="data?.status === 'REJECTED' && data.decisionNote" class="preserve-lines review-reason">驳回原因 · {{ data.decisionNote }}</p>
  <el-button v-else-if="error" link @click="reload">重新加载审核原因</el-button>
</template>

<style scoped>
.review-reason { margin: 4px 0 0; overflow-wrap: anywhere; }
</style>
