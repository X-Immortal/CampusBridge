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
  <section class="page-narrow stack">
    <div class="view-toolbar">
      <div class="view-toolbar__left">
        <h1 class="section-title">积分账户</h1>
      </div>
      <el-button type="primary" :loading="busy" @click="dailyCheckIn">
        <CalendarCheck :size="15" style="margin-right: 5px" aria-hidden="true" />
        每日签到 +5
      </el-button>
    </div>

    <LoadState :loading="accountLoading" :error="accountError" @retry="reloadAccount">
      <div class="points-summary">
        <div class="paper-surface point-tile point-tile--primary">
          <div class="point-tile__head">
            <Coins :size="16" aria-hidden="true" />
            <span>可用积分余额</span>
          </div>
          <strong class="point-tile__value tabular">{{ account?.balance ?? 0 }}</strong>
          <span class="point-tile__sub">每日签到、校园互助与实名奖励均可获得，可用于支付线上报酬</span>
        </div>

        <div class="paper-surface point-tile">
          <div class="point-tile__head">
            <Lock :size="16" aria-hidden="true" />
            <span>暂扣积分</span>
          </div>
          <strong class="point-tile__value tabular">{{ account?.frozenBalance ?? 0 }}</strong>
          <span class="point-tile__sub">已为发布中的线上报酬任务预留，取消或退回后自动释放</span>
        </div>
      </div>
    </LoadState>

    <section class="paper-list">
      <header class="paper-list__head">
        <h2 class="ledger-heading">积分流水明细</h2>
        <span class="muted tabular">第 {{ cursors.length }} 页</span>
      </header>

      <LoadState :loading="loading" :error="error" :empty="!transactions?.items?.length" empty-text="暂无积分流水记录" @retry="reloadTransactions">
        <article v-for="row in transactions?.items ?? []" :key="row.id" class="paper-list__row ledger-row">
          <div class="ledger-row__main">
            <div class="ledger-row__title">
              <DisplayLabel :value="row.type" :labels="pointTransactionTypes" :dot="false" />
              <span v-if="row.remark" class="ledger-row__remark">{{ row.remark }}</span>
            </div>
            <time v-if="row.createdAt" :datetime="row.createdAt" class="muted tabular ledger-row__time">
              {{ formatDateTime(row.createdAt) }}
            </time>
          </div>

          <div class="ledger-row__amounts tabular">
            <div class="ledger-row__deltas">
              <strong
                v-if="(row.balanceDelta ?? 0) !== 0 || (row.frozenDelta ?? 0) === 0"
                class="delta"
                :class="{
                  'delta--pos': (row.balanceDelta ?? 0) > 0,
                  'delta--neg': (row.balanceDelta ?? 0) < 0
                }"
              >
                {{ formatDelta(row.balanceDelta) }}
              </strong>
              <span
                v-if="(row.frozenDelta ?? 0) !== 0"
                class="frozen-delta"
                :class="(row.frozenDelta ?? 0) > 0 ? 'delta--warn' : 'delta--muted'"
              >
                暂扣 {{ formatDelta(row.frozenDelta) }}
              </span>
            </div>
            <span class="muted ledger-row__after">
              可用 {{ row.balanceAfter ?? 0 }}<template v-if="row.frozenAfter"> · 暂扣 {{ row.frozenAfter }}</template>
            </span>
          </div>
        </article>
      </LoadState>

      <footer v-if="cursors.length > 1 || next !== undefined" class="ledger-pager">
        <span class="muted tabular">当前第 {{ cursors.length }} 页</span>
        <div class="actions">
          <button type="button" class="quiet-control" :disabled="cursors.length < 2 || loading" @click="cursors.pop()">上一页</button>
          <button type="button" class="quiet-control" :disabled="next === undefined || loading || Boolean(error)" @click="more">下一页</button>
        </div>
      </footer>
    </section>
  </section>
</template>

<style scoped>
.points-summary {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 280px), 1fr));
  gap: 16px;
}

.point-tile {
  display: grid;
  gap: 6px;
  padding: 20px 22px;
}

.point-tile--primary {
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
  line-height: 1.5;
}

.ledger-heading {
  margin: 0;
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
}

.ledger-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 20px;
}

.ledger-row__main {
  display: grid;
  gap: 4px;
  min-width: 0;
  flex: 1 1 260px;
}

.ledger-row__title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.ledger-row__remark {
  font-size: var(--font-size-sm);
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.ledger-row__time {
  font-size: var(--font-size-xs);
}

.ledger-row__amounts {
  display: grid;
  justify-items: end;
  gap: 2px;
  flex-shrink: 0;
}

.ledger-row__deltas {
  display: inline-flex;
  align-items: baseline;
  gap: 8px;
}

.delta {
  font-size: var(--font-size-lg);
  font-weight: 700;
}

.frozen-delta {
  font-size: var(--font-size-xs);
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

.ledger-row__after {
  font-size: var(--font-size-xs);
}

.ledger-pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 20px;
  border-top: 1px solid var(--color-border-soft);
}
</style>
