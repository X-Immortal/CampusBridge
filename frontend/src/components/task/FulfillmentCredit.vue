<script setup lang="ts">
import { computed, watch } from 'vue'
import { ChevronRight } from '@lucide/vue'
import { creditHistory } from '@/api/account'
import type { Schema } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { settlementCredits } from '@/composables/task/taskState'

const props = defineProps<{ fulfillmentId: number; disputeId?: number }>()
const { data, load, loading } = useRequest<Schema<'CreditHistoryView'>[]>()
const entries = computed(() => settlementCredits(data.value ?? [], props.fulfillmentId, props.disputeId))

watch(() => props.fulfillmentId, () => {
  void load(async () => (await creditHistory({ page: 1, size: 30 })).items ?? [])
}, { immediate: true })
</script>

<template>
  <router-link v-if="!loading" class="credit" :to="{ name: 'account', query: { section: 'credit' } }">
    <template v-if="entries.length">
      我的信用
      <strong v-for="entry in entries" :key="entry.id" :title="entry.reason" class="tabular">
        {{ (entry.changeValue ?? 0) > 0 ? '+' : '' }}{{ entry.changeValue }}
      </strong>
    </template>
    <template v-else>查看信用记录</template>
    <ChevronRight :size="14" />
  </router-link>
</template>

<style scoped>
.credit { display: inline-flex; align-items: center; gap: 5px; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.credit:hover { color: var(--color-brand); }
</style>
