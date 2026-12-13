<script setup lang="ts">
import { computed, watch } from 'vue'
import { creditHistory } from '@/api/account'
import type { Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { settlementCredits } from '@/composables/task/taskState'

const props = defineProps<{ fulfillmentId: number; disputeId?: number }>()
const { data, load } = useRequest<Schema<'CreditHistoryView'>[]>()
const entries = computed(() => settlementCredits(data.value ?? [], props.fulfillmentId, props.disputeId))

watch(() => props.fulfillmentId, () => {
  void load(async () => (await creditHistory({ page: 1, size: 30 })).items ?? [])
}, { immediate: true })
</script>

<template>
  <router-link class="action-link" :to="{ name: 'account', query: { section: 'credit' } }">
    <template v-if="entries.length">
      <span v-for="entry in entries" :key="entry.id">{{ entry.reason }} · 信用 {{ (entry.changeValue ?? 0) > 0 ? '+' : '' }}{{ entry.changeValue }}</span>
    </template>
    <template v-else>查看信用记录</template>
  </router-link>
</template>
