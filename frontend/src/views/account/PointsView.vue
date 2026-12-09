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
  <section class="page-detail">
    <h1 class="sr-only">积分账户</h1>

    <div class="profile-layout">
      <aside class="browse-rail points-rail" aria-label="积分概览与签到">
        <LoadState :loading="accountLoading && !account" :error="accountError" @retry="reloadAccount">
          <section class="paper-surface wallet-card point-tile--primary">
            <div class="wallet-card__head">
              <span class="wallet-card__label">
                <Coins :size="15" aria-hidden="true" />
                可用积分余额
              </span>
              <span class="wallet-card__rate">1 积分 = ¥1</span>
            </div>
            <strong class="wallet-card__balance tabular">{{ account?.balance ?? 0 }}</strong>

            <div class="wallet-card__frozen">
              <span class="wallet-card__frozen-label">
                <Lock :size="13" aria-hidden="true" />
                任务暂扣积分
              </span>
              <strong class="tabular">{{ account?.frozenBalance ?? 0 }}</strong>
            </div>
          </section>

          <section class="paper-surface checkin-card">
            <div class="checkin-card__copy">
              <h2>每日签到</h2>
              <p class="muted">{{ checkedInToday ? '今日已领取 5 积分，明天可继续签到' : '按北京时间每日签到领取 5 积分' }}</p>
            </div>
            <el-button
              :type="checkedInToday ? 'success' : 'primary'"
              :plain="checkedInToday"
              :disabled="checkedInToday"
              :loading="busy"
              class="checkin-card__btn"
              @click="dailyCheckIn"
            >
              <CheckCircle2 v-if="checkedInToday" :size="15" style="margin-right: 5px" aria-hidden="true" />
              <CalendarCheck v-else :size="15" style="margin-right: 5px" aria-hidden="true" />
              {{ checkedInToday ? '今日已签到' : '立即签到 +5' }}
            </el-button>
          </section>

          <section class="paper-surface wallet-tips">
            <h2><ShieldCheck :size="14" aria-hidden="true" /> 积分与托管说明</h2>
            <ul>
              <li>首次完成校园实名认证可获 100 积分奖励。</li>
              <li>发布线上支付任务时积分将进入暂扣，验收确认后自动结算给接单同学。</li>
              <li>取消任务、审核驳回或裁决退款后，暂扣积分自动原路释放。</li>
            </ul>
          </section>
        </LoadState>
      </aside>

      <div class="browse-main">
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
      </div>
    </div>
  </section>
</template>

<style scoped>
.wallet-card {
  display: grid;
  gap: 10px;
  padding: 20px;
}

.point-tile--primary {
  border-color: var(--color-gold-border);
}

.wallet-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.wallet-card__label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-gold);
}

.wallet-card__rate {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.wallet-card__balance {
  font-size: 2.35rem;
  line-height: 1.1;
  color: var(--color-gold);
}

.wallet-card__frozen {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 12px;
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
  font-size: var(--font-size-sm);
}

.wallet-card__frozen-label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--color-text-secondary);
}

.checkin-card {
  display: grid;
  gap: 12px;
  padding: 18px 20px;
}

.checkin-card__copy {
  display: grid;
  gap: 4px;
}

.checkin-card__copy h2 {
  margin: 0;
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
}

.checkin-card__copy p {
  margin: 0;
  font-size: var(--font-size-xs);
  line-height: 1.5;
}

.checkin-card__btn {
  width: 100%;
}

.wallet-tips {
  display: grid;
  gap: 8px;
  padding: 16px 18px;
}

.wallet-tips h2 {
  margin: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--font-size-xs);
  font-weight: 700;
  color: var(--color-text-secondary);
}

.wallet-tips ul {
  margin: 0;
  padding-left: 16px;
  display: grid;
  gap: 6px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
  line-height: 1.55;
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
</style>
