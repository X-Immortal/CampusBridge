<script setup lang="ts">
import { ref, watch } from 'vue'
import { creditHistory } from '@/api/account'
import type { Result, Schema } from '@/api/types'
import { creditLevels } from '@/constants/account'
import { useInboxStore } from '@/stores/inbox'
import { useRequest } from '@/composables/useRequest'
import { formatDateTime } from '@/composables/presentation'
import RecordRow from '@/components/shared/RecordRow.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const inbox = useInboxStore()
const page = ref(1)
const { data, error, loading, load } = useRequest<Result<'creditHistory'>>()
const reload = () => load(() => creditHistory({ page: page.value, size: 12 }))
watch(page, reload, { immediate: true })
void inbox.refreshProfile().catch(() => undefined)

function target(row: Schema<'CreditHistoryView'>) {
  if (row.sourceType === 'DISPUTE' && row.sourceId) return { name: 'dispute-detail', params: { disputeId: row.sourceId } }
  if (row.fulfillmentId) return { name: 'fulfillment-detail', params: { fulfillmentId: row.fulfillmentId } }
  if (row.sourceType === 'VERIFICATION') return { name: 'account', query: { section: 'verification' } }
}
</script>
<template>
  <div class="stack">
    <strong v-if="inbox.profile?.creditLevel">当前信用 {{ inbox.profile.creditScore }} 分 · {{ creditLevels[inbox.profile.creditLevel] }}</strong>
    <LoadState :loading="loading" :error="error" :empty="!data?.items?.length" empty-text="还没有信用变动" @retry="reload">
      <div>
        <RecordRow v-for="row in data?.items" :key="row.id" :title="row.reason" :to="target(row)"
          :meta="[formatDateTime(row.createdAt), '变动后 ' + row.scoreAfter + ' 分']">
          <template #amount><strong class="tabular">{{ (row.changeValue ?? 0) > 0 ? '+' : '' }}{{ row.changeValue }} 分</strong></template>
        </RecordRow>
      </div>
    </LoadState>
    <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
  </div>
</template>
