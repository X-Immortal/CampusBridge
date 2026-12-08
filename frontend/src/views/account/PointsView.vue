<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { CalendarCheck, Coins, Lock } from '@lucide/vue'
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
  if (await run(async () => { account.value = await checkIn() }, '签到成功，已获得 5 积分')) {
    if (before.value === undefined) await reloadTransactions()
    else cursors.value = [undefined]
  }
}

function more() {
  if (next.value !== undefined) cursors.value.push(next.value)
}

function formatDelta(delta?: number | null) {
  if (!delta) return '0'
  return delta > 0 ? `+${delta}` : String(delta)
}
</script>

<template>
  <section class="stack">
    <header class="page-head">
      <div class="page-head__titles">
        <h1 class="section-title">积分账户</h1>
      </div>
      <el-button type="primary" :loading="busy" @click="dailyCheckIn">
        <CalendarCheck :size="15" style="margin-right: 5px" aria-hidden="true" />
        每日签到 +5
      </el-button>
    </header>

    <LoadState :loading="accountLoading" :error="accountError" @retry="reloadAccount">
      <div class="points-summary">
        <div class="point-tile point-tile--primary">
          <div class="point-tile__head">
            <Coins :size="16" aria-hidden="true" />
            <span>可用积分余额</span>
          </div>
          <strong class="point-tile__value tabular">{{ account?.balance ?? 0 }}</strong>
          <span class="point-tile__sub">可用于支付线上报酬，1 积分 = ¥1</span>
        </div>

        <div class="point-tile">
          <div class="point-tile__head">
            <Lock :size="16" aria-hidden="true" />
            <span>暂扣积分</span>
          </div>
          <strong class="point-tile__value tabular">{{ account?.frozenBalance ?? 0 }}</strong>
          <span class="point-tile__sub">已为发布的任务预留，取消后退回</span>
        </div>
      </div>
    </LoadState>

    <el-card header="积分流水明细">
      <LoadState :loading="loading" :error="error" :empty="!transactions?.items?.length" empty-text="暂无积分流水记录" @retry="reloadTransactions">
        <el-table :data="transactions?.items ?? []">
          <el-table-column label="类型" min-width="120">
            <template #default="{ row }">
              <DisplayLabel :value="row.type" :labels="pointTransactionTypes" :dot="false" />
            </template>
          </el-table-column>
          <el-table-column label="可用变动" width="105" align="right">
            <template #default="{ row }">
              <span
                class="delta tabular"
                :class="{
                  'delta--pos': (row.balanceDelta ?? 0) > 0,
                  'delta--neg': (row.balanceDelta ?? 0) < 0
                }"
              >
                {{ formatDelta(row.balanceDelta) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="可用余额" width="95" align="right">
            <template #default="{ row }"><span class="tabular">{{ row.balanceAfter ?? 0 }}</span></template>
          </el-table-column>
          <el-table-column label="冻结变动" width="105" align="right">
            <template #default="{ row }">
              <span
                class="delta tabular"
                :class="{
                  'delta--warn': (row.frozenDelta ?? 0) > 0,
                  'delta--muted': (row.frozenDelta ?? 0) <= 0
                }"
              >
                {{ formatDelta(row.frozenDelta) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="冻结余额" width="95" align="right">
            <template #default="{ row }"><span class="tabular">{{ row.frozenAfter ?? 0 }}</span></template>
          </el-table-column>
          <el-table-column prop="remark" label="说明" min-width="190" show-overflow-tooltip />
          <el-table-column label="发生时间" min-width="156">
            <template #default="{ row }"><span class="muted tabular">{{ formatDateTime(row.createdAt) }}</span></template>
          </el-table-column>
        </el-table>
      </LoadState>
      <div class="ledger-pager">
        <span class="muted tabular">第 {{ cursors.length }} 批</span>
        <div class="actions">
          <el-button size="small" :disabled="cursors.length < 2 || loading" @click="cursors.pop()">上一批</el-button>
          <el-button size="small" :disabled="next === undefined || loading || Boolean(error)" @click="more">下一批</el-button>
        </div>
      </div>
    </el-card>
  </section>
</template>

<style scoped>
.points-summary {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 260px), 1fr));
  gap: 16px;
}

.point-tile {
  display: grid;
  gap: 6px;
  padding: 20px 22px;
  background: var(--color-surface);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
}

.point-tile--primary {
  background: var(--color-gold-bg);
}

:root[data-style='modern'] .point-tile--primary {
  background: linear-gradient(135deg, var(--color-surface) 0%, var(--color-gold-bg) 100%);
  border-color: var(--color-gold-border);
}

.point-tile__head {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text-secondary);
}

.point-tile--primary .point-tile__head {
  color: var(--color-gold);
}

.point-tile__value {
  font-size: 2rem;
  line-height: 1.15;
  color: var(--color-text);
}

.point-tile--primary .point-tile__value {
  color: var(--color-gold);
}

.point-tile__sub {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.delta {
  font-weight: 600;
}

.delta--pos {
  color: var(--color-success-text);
}

.delta--neg {
  color: var(--color-danger-text);
}

.delta--warn {
  color: var(--color-warning-text);
}

.delta--muted {
  color: var(--color-text-muted);
}

.ledger-pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 14px;
}
</style>
