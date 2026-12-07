<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { checkIn, getPointAccount, listTransactions } from '@/api/account'
import type { Result } from '@/api/types'
import { pointTransactionTypes } from '@/constants/account'
import { formatDateTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'

const cursors = ref<(number | undefined)[]>([undefined])
const before = computed(() => cursors.value.at(-1))
const { data: account, loading: accountLoading, error: accountError, load: loadAccount } = useRequest<Result<'account'>>()
const { data: transactions, loading, error, load } = useRequest<Result<'transactions'>>()
const { busy, run } = useAction()
const reloadAccount = () => loadAccount(getPointAccount)
const reloadTransactions = () => load(() => listTransactions({ before: before.value, size: 20 }))
const next = computed(() => {
  const items = transactions.value?.items ?? []
  return (transactions.value?.total ?? 0) > items.length ? items.at(-1)?.id : undefined
})

void reloadAccount()
watch(before, reloadTransactions, { immediate: true })

async function dailyCheckIn() {
  if (await run(async () => { account.value = await checkIn() }, '签到成功')) {
    if (before.value === undefined) await reloadTransactions()
    else cursors.value = [undefined]
  }
}

function more() {
  if (next.value !== undefined) cursors.value.push(next.value)
}
</script>

<template>
  <div class="stack">
    <el-card>
      <h1 class="section-title">积分账户</h1>
      <LoadState :loading="accountLoading" :error="accountError" @retry="reloadAccount">
        <div class="actions">
          <el-statistic title="可用积分" :value="account?.balance ?? 0" />
          <el-statistic title="冻结积分" :value="account?.frozenBalance ?? 0" />
          <el-button type="primary" :loading="busy" @click="dailyCheckIn">每日签到</el-button>
        </div>
      </LoadState>
    </el-card>
    <el-card>
      <h2 class="section-title">积分流水</h2>
      <LoadState :loading="loading" :error="error" :empty="!transactions?.items?.length" @retry="reloadTransactions">
        <el-table :data="transactions?.items ?? []">
          <el-table-column label="类型" min-width="115">
            <template #default="{ row }"><DisplayLabel :value="row.type" :labels="pointTransactionTypes" /></template>
          </el-table-column>
          <el-table-column prop="balanceDelta" label="可用变动" width="95" />
          <el-table-column prop="balanceAfter" label="可用余额" width="95" />
          <el-table-column prop="frozenDelta" label="冻结变动" width="95" />
          <el-table-column prop="frozenAfter" label="冻结余额" width="95" />
          <el-table-column prop="remark" label="备注" min-width="180" />
          <el-table-column label="时间" min-width="160">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
        </el-table>
      </LoadState>
      <div class="actions">
        <el-button :disabled="cursors.length < 2 || loading" @click="cursors.pop()">上一批</el-button>
        <el-button :disabled="next === undefined || loading || Boolean(error)" @click="more">下一批</el-button>
      </div>
    </el-card>
  </div>
</template>
