<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { CalendarCheck, CheckCircle2, Coins, Lock, ShieldCheck } from '@lucide/vue'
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
const checkedInToday = computed(() => Boolean(account.value?.checkedInToday))
const next = computed(() => {
  const items = transactions.value?.items ?? []
  return (transactions.value?.total ?? 0) > items.length ? items.at(-1)?.id : undefined
})

void reloadAccount()
watch(before, reloadTransactions, { immediate: true })

async function dailyCheckIn() {
  if (checkedInToday.value) return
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
    <header class="wallet-head">
      <h1 class="section-title">积分账户</h1>
      <span class="wallet-head__rate">1 积分 = ¥1，仅用于站内任务托管结算</span>
    </header>

    <LoadState :loading="accountLoading && !account" :error="accountError" @retry="reloadAccount">
      <div class="wallet-strip">
        <section class="paper-surface wallet-metric point-tile--primary">
          <span class="wallet-metric__label wallet-metric__label--gold">
            <Coins :size="15" aria-hidden="true" />
            可用积分余额
          </span>
          <strong class="wallet-metric__value wallet-metric__value--gold tabular">{{ account?.balance ?? 0 }}</strong>
          <span class="wallet-metric__sub">可直接用于发布线上支付任务</span>
        </section>

        <section class="paper-surface wallet-metric">
          <span class="wallet-metric__label">
            <Lock :size="15" aria-hidden="true" />
            任务暂扣积分
          </span>
          <strong class="wallet-metric__value tabular">{{ account?.frozenBalance ?? 0 }}</strong>
          <span class="wallet-metric__sub">履约验收后结算，取消或退款原路释放</span>
        </section>

        <section class="paper-surface wallet-checkin">
          <div class="wallet-checkin__copy">
            <h2>每日签到</h2>
            <p class="muted">{{ checkedInToday ? '今日已领取 5 积分，明天可继续签到' : '按北京时间每日签到领取 5 积分' }}</p>
          </div>
          <el-button
            :type="checkedInToday ? 'success' : 'primary'"
            :plain="checkedInToday"
            :disabled="checkedInToday"
            :loading="busy"
            class="wallet-checkin__btn"
            @click="dailyCheckIn"
          >
            <CheckCircle2 v-if="checkedInToday" :size="15" style="margin-right: 5px" aria-hidden="true" />
            <CalendarCheck v-else :size="15" style="margin-right: 5px" aria-hidden="true" />
            {{ checkedInToday ? '今日已签到' : '立即签到 +5' }}
          </el-button>
        </section>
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

    <footer class="wallet-rules" aria-label="积分与托管说明">
      <span class="wallet-rules__title"><ShieldCheck :size="14" aria-hidden="true" /> 托管规则</span>
      <span>首次完成校园实名认证获 100 积分；线上支付任务暂扣积分由平台托管，验收确认后自动结算给接单同学。</span>
    </footer>
  </section>
</template>

<style scoped>
.wallet-head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px 16px;
}

.wallet-head__rate {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.wallet-strip {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.wallet-metric,
.wallet-checkin {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 8px;
  padding: 18px 20px;
}

.point-tile--primary {
  border-color: var(--color-gold-border);
}

.wallet-metric__label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-text-secondary);
}

.wallet-metric__label--gold {
  color: var(--color-gold);
}

.wallet-metric__value {
  font-size: 2rem;
  line-height: 1.1;
  color: var(--color-text);
}

.wallet-metric__value--gold {
  color: var(--color-gold);
}

.wallet-metric__sub {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.wallet-checkin__copy {
  display: grid;
  gap: 4px;
}

.wallet-checkin__copy h2 {
  margin: 0;
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
}

.wallet-checkin__copy p {
  margin: 0;
  font-size: var(--font-size-xs);
  line-height: 1.5;
}

.wallet-checkin__btn {
  width: 100%;
  margin-top: 4px;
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
  flex: 1 1 240px;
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

.wallet-rules {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 12px;
  padding: 2px 4px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  line-height: 1.55;
}

.wallet-rules__title {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-weight: 600;
  color: var(--color-text-secondary);
}

@media (max-width: 780px) {
  .wallet-strip {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
