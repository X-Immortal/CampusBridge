<script setup lang="ts">
import { formatDateTime } from '@/composables/presentation'
import { watch } from 'vue'
import { listTaskFulfillments } from '@/api/task'
import type { Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { fulfillmentStatuses } from '@/constants/task'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'

const props = defineProps<{ taskId: number; activeId?: number }>()
const { data, loading, error, load } = useRequest<Schema<'FulfillmentView'>[]>()

function reload() {
  return load(() => listTaskFulfillments(props.taskId))
}

watch(() => props.taskId, reload, { immediate: true })
</script>

<template>
  <el-card v-if="loading || error || data?.length">
    <template #header>履约记录</template>
    <LoadState :loading="loading" :error="error" @retry="reload">
      <div class="stack">
        <div v-for="item in data" :key="item.id" class="actions">
          <router-link v-if="item.id" :to="{ name: 'fulfillment-detail', params: { fulfillmentId: item.id } }">
            履约 #{{ item.id }}
          </router-link>
          <DisplayLabel :value="item.status" :labels="fulfillmentStatuses" />
          <el-tag v-if="item.id === activeId" type="info" effect="plain">当前履约</el-tag>
          <span class="muted">接单于 {{ formatDateTime(item.acceptedAt) }}</span>
        </div>
      </div>
    </LoadState>
  </el-card>
</template>
