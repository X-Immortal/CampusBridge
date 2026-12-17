<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { CalendarCheck, CheckCircle2, Coins, Lock } from '@lucide/vue'
import { checkIn, frozenTasks, getPointAccount, listTransactions } from '@/api/account'
import type { Result } from '@/api/types'
import { pointTransactionTypes } from '@/constants/account'
import { checkInCalendar, formatDateTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import RecordRow from '@/components/shared/RecordRow.vue'
import MyShell from '@/components/account/MyShell.vue'

import PagePagination from '@/components/shared/PagePagination.vue'
import { useQueryChoice } from '@/composables/useQueryChoice'

const panel = useQueryChoice('panel', ['transactions', 'frozen'] as const, 'transactions')
const page = ref(1)
const frozen = useRequest<Result<'frozenTasks'>>()
const loadFrozen = () => frozen.load(() => frozenTasks({ page: page.value, size: 10 }))
watch([panel, page], () => { if (panel.value === 'frozen') void loadFrozen() }, { immediate: true })

const cursors = ref<(number | undefined)[]>([undefined])
const before = computed(() => cursors.value.at(-1))
const { data: account, load: loadAccount } = useRequest<Result<'account'>>()
const { data: transactions, loading, error, load } = useRequest<Result<'transactions'>>()
const { busy, run } = useAction()
const reloadAccount = () => loadAccount(getPointAccount)
const reloadTransactions = () => load(() => listTransactions({ before: before.value, size: 20 }))
const checkedInToday = computed(() => Boolean(account.value?.checkedInToday))
const calendar = computed(() => checkInCalendar(account.value?.recentCheckInDates))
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
  <MyShell>
    <header class="mine-head">
      <h1 class="mine-head__title">积分账户</h1>
    </header>

    <section class="wallet-bar paper-surface tabular">
      <div class="wallet-bar__balance">
        <span class="wallet-bar__label"><Coins :size="15" aria-hidden="true" />可用积分</span>
        <strong>{{ account?.balance ?? 0 }}</strong>
      </div>
      <button type="button" class="wallet-bar__frozen" @click="panel = 'frozen'">
        <span class="wallet-bar__label"><Lock :size="13" aria-hidden="true" />冻结明细 ›</span>
        <strong>{{ account?.frozenBalance ?? 0 }}</strong>
        <span class="muted">完成后结算给接单者，取消则退回</span>
      </button>
      <el-button
        class="wallet-bar__action"
        :type="checkedInToday ? 'success' : 'primary'"
        :plain="checkedInToday"
        :disabled="checkedInToday"
        :loading="busy"
        @click="dailyCheckIn"
      >
        <CheckCircle2 v-if="checkedInToday" :size="15" style="margin-right: 5px" aria-hidden="true" />
        <CalendarCheck v-else :size="15" style="margin-right: 5px" aria-hidden="true" />
        {{ checkedInToday ? '今日已签到' : '每日签到 +5' }}
      </el-button>
    </section>

    <section v-if="account" class="check-in tabular" aria-label="签到日历">
      <strong>近七天已签到 {{ account.recentCheckInDates?.length ?? 0 }} 天</strong>
      <ol>
        <li v-for="day in calendar" :key="day.date" :class="{ checked: day.checked }">
          <time :datetime="day.date">{{ day.date.slice(5).replace('-', '/') }}</time>
          <CheckCircle2 v-if="day.checked" :size="16" aria-label="已签到" />
          <span v-else aria-label="未签到">—</span>
        </li>
      </ol>
    </section>
    <div class="mine-tabs">
      <button class="mine-tab" :class="{ 'is-active': panel === 'transactions' }" @click="panel = 'transactions'">积分流水</button>
      <button class="mine-tab" :class="{ 'is-active': panel === 'frozen' }" @click="panel = 'frozen'">冻结中的任务</button>
    </div>
    <section v-if="panel === 'frozen'" class="stack">
      <LoadState :loading="frozen.loading.value" :error="frozen.error.value" :empty="!frozen.data.value?.total" empty-text="当前没有冻结中的任务" @retry="loadFrozen">
        <div>
          <RecordRow v-for="row in frozen.data.value?.items" :key="row.taskId" :title="row.title" :meta="[formatDateTime(row.createdAt)]"
            :to="row.taskId ? { name: 'task-detail', params: { taskId: row.taskId } } : undefined">
            <template #amount>冻结 {{ row.amount }} 积分</template>
          </RecordRow>
        </div>
      </LoadState>
      <PagePagination v-model="page" :total="frozen.data.value?.total" :size="frozen.data.value?.size" />
    </section>
    <section v-else class="ledger">
      <LoadState :loading="loading" :error="error" :empty="!transactions?.items?.length" empty-text="暂无积分流水" @retry="reloadTransactions">
        <RecordRow
          v-for="row in transactions?.items ?? []"
          :key="row.id"
          :title="row.type ? pointTransactionTypes[row.type] : '积分变动'"
          :description="row.remark"
          :meta="[row.createdAt ? formatDateTime(row.createdAt) : undefined]"
        >
          <template #status>
            <router-link
              v-if="row.bizType === 'TASK' && row.bizId"
              class="action-link"
              :to="{ name: 'task-detail', params: { taskId: row.bizId } }"
            >
              对应任务
            </router-link>
          </template>
          <template #amount>
            <span class="ledger-amount tabular">
              <strong
                v-if="(row.balanceDelta ?? 0) !== 0 || (row.frozenDelta ?? 0) === 0"
                class="ledger-delta"
                :class="{
                  'is-pos': (row.balanceDelta ?? 0) > 0,
                  'is-neg': (row.balanceDelta ?? 0) < 0
                }"
              >
                {{ formatDelta(row.balanceDelta) }}
              </strong>
              <span class="ledger-after">
                可用 {{ row.balanceAfter ?? 0 }}<template v-if="row.frozenAfter"> · 暂扣 {{ row.frozenAfter }}</template>
              </span>
            </span>
          </template>
        </RecordRow>
      </LoadState>

      <footer v-if="cursors.length > 1 || next !== undefined" class="ledger-pager">
        <span class="muted tabular">当前第 {{ cursors.length }} 页</span>
        <div class="actions">
          <button type="button" class="quiet-control" :disabled="cursors.length < 2 || loading" @click="cursors.pop()">上一页</button>
          <button type="button" class="quiet-control" :disabled="next === undefined || loading || Boolean(error)" @click="more">下一页</button>
        </div>
      </footer>
    </section>

  </MyShell>
</template>

<style scoped>
.check-in {
  margin-block: 16px;
  font-size: var(--font-size-sm);
}
.check-in ol {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px;
  padding: 0;
  margin: 8px 0 0;
}
.check-in li {
  display: grid;
  justify-items: center;
  gap: 6px;
  padding-block: 8px;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
}
.check-in .checked {
  color: var(--el-color-success-dark-2);
  background: var(--el-color-success-light-9);
  border-radius: 8px;
}
button.wallet-bar__frozen { border: none; background: transparent; color: inherit; text-align: left; }
.wallet-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px 32px;
  padding: 18px 20px;
}

.wallet-bar__balance,

.wallet-bar__frozen {
  display: grid;
  gap: 2px;
}

.wallet-bar__label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.wallet-bar__balance strong {
  font-size: 1.9rem;
  line-height: 1.1;
  color: var(--color-gold);
}

.wallet-bar__frozen strong {
  font-size: 1.15rem;
  line-height: 1.2;
}

.wallet-bar__frozen .muted {
  font-size: var(--font-size-xs);
}

.wallet-bar__action {
  margin-left: auto;
}

.ledger__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 6px 2px 10px;
}

.ledger__title {
  margin: 0;
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
}

.ledger-amount {
  display: grid;
  justify-items: end;
  gap: 2px;
}

.ledger-delta {
  font-size: var(--font-size-lg);
  font-weight: 700;
}

.ledger-delta.is-pos {
  color: var(--color-success-text);
}

.ledger-delta.is-neg {
  color: var(--color-danger-text);
}

.ledger-after {
  color: var(--color-text-muted);
}

.ledger-after {
  font-size: var(--font-size-xs);
}

@media (max-width: 700px) {
  .ledger-amount {
    display: flex;
    align-items: baseline;
    gap: 10px;
  }
}

.ledger-pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 2px;
  border-top: 1px solid var(--color-divider);
}
</style>
