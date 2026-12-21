<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import HelpTip from '@/components/shared/HelpTip.vue'
import { computed, ref, watch } from 'vue'
import { CalendarCheck, CheckCircle2, ChevronRight, Coins, Lock } from '@lucide/vue'
import { checkIn, frozenTasks, getPointAccount, listTransactions } from '@/api/account'
import type { Result } from '@/api/types'
import MyShell from '@/components/account/MyShell.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import { announceCheckIn, refreshOnChange } from '@/composables/tabChanges'
import { pointEntry } from '@/composables/points'
import { checkInCalendar, formatRecordTime } from '@/composables/presentation'
import { useQueryChoice } from '@/composables/useQueryChoice'
import { useAction, useRequest } from '@/composables/useRequest'
import { pointTransactionTypes } from '@/constants/account'

const panel = useQueryChoice('panel', ['transactions', 'frozen'] as const, 'transactions')
const page = ref(1)
const frozen = useRequest<Result<'frozenTasks'>>()
const loadFrozen = () => frozen.load(() => frozenTasks({ page: page.value, size: 10 }))
watch([panel, page], () => { if (panel.value === 'frozen') void loadFrozen() }, { immediate: true })

const cursors = ref<(number | undefined)[]>([undefined])
const before = computed(() => cursors.value.at(-1))
const { data: account, load: loadAccount, loading: accountLoading, error: accountError } = useRequest<Result<'account'>>()
const { data: transactions, loading, error, load } = useRequest<Result<'transactions'>>()
const { busy, run } = useAction()
const reloadAccount = () => loadAccount(getPointAccount)
const reloadTransactions = () => load(() => listTransactions({ before: before.value, size: 20 }))
const checkedInToday = computed(() => Boolean(account.value?.checkedInToday))
const calendar = computed(() => checkInCalendar(account.value?.recentCheckInDates))
const entries = computed(() => (transactions.value?.items ?? []).map(row => ({ ...row, ...pointEntry(row) })))
const next = computed(() => {
  const items = transactions.value?.items ?? []
  return (transactions.value?.total ?? 0) > items.length ? items.at(-1)?.id : undefined
})

void reloadAccount()
watch(before, reloadTransactions, { immediate: true })

async function dailyCheckIn() {
  if (checkedInToday.value) return
  if (await run(async () => { account.value = await checkIn() })) announceCheckIn()
}

refreshOnChange(change => change.kind === 'check-in', () => {
  if (!checkedInToday.value) void reloadAccount()
  if (before.value === undefined) void reloadTransactions()
  else cursors.value = [undefined]
})

function more() {
  if (next.value !== undefined) cursors.value.push(next.value)
}
</script>

<template>
  <MyShell>
    <h1 class="mine-head__title">积分账户</h1>
    <LoadState :loading="accountLoading" :error="accountError" @retry="reloadAccount">
      <section class="wallet-bar paper-surface tabular" aria-label="积分余额">
        <div class="balance">
          <span><Coins :size="15" aria-hidden="true" />可用积分</span>
          <strong>{{ account?.balance ?? '—' }}</strong>
        </div>
        <div class="frozen">
          <button type="button" class="frozen-link" @click="panel = 'frozen'">
            <span><Lock :size="14" aria-hidden="true" />冻结积分</span>
            <strong>{{ account?.frozenBalance ?? '—' }}<ChevronRight :size="14" aria-hidden="true" /></strong>
          </button>
          <HelpTip label="冻结积分" text="发布任务时，平台会冻结用于支付报酬的积分。任务完成后，积分转给接单人。审核未通过或任务取消后，积分退回你的账户。" />
        </div>
        <el-button
          class="check-in-action" aria-live="polite"
          :type="checkedInToday ? 'success' : 'primary'"
          :plain="checkedInToday"
          :disabled="checkedInToday || !account"
          :loading="busy"
          @click="dailyCheckIn"
        >
          <component :is="checkedInToday ? CheckCircle2 : CalendarCheck" v-if="!busy" :size="15" aria-hidden="true" />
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
    </LoadState>

    <section class="ledger tabular">
      <div class="mine-tabs" role="group" aria-label="积分明细">
        <button
          type="button" class="mine-tab" :class="{ 'is-active': panel === 'transactions' }"
          :aria-pressed="panel === 'transactions'" @click="panel = 'transactions'"
        >积分流水</button>
        <button
          type="button" class="mine-tab" :class="{ 'is-active': panel === 'frozen' }"
          :aria-pressed="panel === 'frozen'" @click="panel = 'frozen'"
        >冻结明细</button>
      </div>
      <LoadState skeleton="list"
        v-if="panel === 'frozen'"
        :loading="frozen.loading.value" :error="frozen.error.value"
        :empty="!frozen.data.value?.items?.length" illustration="notebook" empty-text="暂无冻结积分" @retry="loadFrozen"
      >
        <article v-for="row in frozen.data.value?.items" :key="row.taskId" class="ledger-row">
          <div>
            <BrowseLink v-if="row.taskId" class="card-link" :to="{ name: 'task-detail', params: { taskId: row.taskId } }">
              <strong>{{ row.title }}</strong>
            </BrowseLink>
            <strong v-else>{{ row.title }}</strong>
            <time v-if="row.createdAt" :datetime="row.createdAt">{{ formatRecordTime(row.createdAt) }}</time>
          </div>
          <strong>{{ row.amount }} 积分</strong>
        </article>
        <PagePagination v-model="page" :total="frozen.data.value?.total" :size="frozen.data.value?.size" :pager-count="5" />
      </LoadState>
      <template v-else>
        <LoadState skeleton="list" :loading="loading" :error="error" :empty="!entries.length" illustration="notebook" empty-text="暂无积分流水" @retry="reloadTransactions">
          <article v-for="row in entries" :key="row.id" class="ledger-row">
            <div>
              <strong>{{ row.type ? pointTransactionTypes[row.type] : '积分变动' }}</strong>
              <div class="ledger-meta">
                <time v-if="row.createdAt" :datetime="row.createdAt">{{ formatRecordTime(row.createdAt) }}</time>
                <BrowseLink
                  v-if="row.bizType === 'TASK' && row.bizId" class="action-link"
                  :to="{ name: 'task-detail', params: { taskId: row.bizId } }"
                >查看任务</BrowseLink>
              </div>
            </div>
            <div class="ledger-amount">
              <strong :class="{ income: row.income }">{{ row.amount }}</strong>
              <span>{{ row.after }}</span>
            </div>
          </article>
        </LoadState>
        <footer v-if="cursors.length > 1 || next !== undefined" class="ledger-pager">
          <span class="muted">当前第 {{ cursors.length }} 页</span>
          <div class="actions">
            <button type="button" class="quiet-control" :disabled="cursors.length < 2 || loading" @click="cursors.pop()">上一页</button>
            <button type="button" class="quiet-control" :disabled="next === undefined || loading || Boolean(error)" @click="more">下一页</button>
          </div>
        </footer>
      </template>
    </section>
  </MyShell>
</template>

<style scoped>
.wallet-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px 28px;
  padding: 15px 18px;
  border: 1px solid var(--color-border);
}
.balance, .frozen-link { display: grid; justify-items: start; gap: 4px; }
.frozen { display: flex; align-items: flex-start; }
.frozen-link { border: 0; padding: 0; background: transparent; color: inherit; }
.frozen strong { display: flex; gap: 4px; align-items: center; }
.balance span, .frozen span {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}
.wallet-bar strong { font-size: 1.5625rem; line-height: 1.15; }
.balance strong { color: var(--color-gold); }
.frozen-link:hover, .frozen-link:hover span { color: var(--color-brand); }
.check-in-action { margin-left: auto; }
.check-in-action svg { margin-right: 5px; }
.check-in-action.el-button--success:disabled {
  background: var(--color-success-bg);
  border-color: var(--color-success-border);
  color: var(--color-success-text);
}

.check-in { font-size: var(--font-size-sm); }
.check-in ol {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 3px;
  padding: 0;
  margin: 6px 0 0;
}
.check-in li {
  display: grid;
  place-items: center;
  gap: 2px;
  padding-block: 4px;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
}
.check-in .checked {
  color: var(--color-success-text);
  background: var(--color-success-bg);
  border-radius: var(--radius-control);
  font-weight: 600;
}

.mine-tabs { gap: 24px; }
.mine-tab { padding-inline: 0; font-weight: 500; font-size: var(--font-size-base); }
.mine-tab.is-active { color: var(--color-brand); font-weight: 700; }
.mine-tab.is-active::after { inset-inline: 0; }

.ledger-row {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1fr) fit-content(55%);
  align-items: center;
  gap: 10px;
  padding: 14px 1px;
  overflow-wrap: anywhere;
}
.ledger-row + .ledger-row { border-top: 1px solid var(--color-border-soft); }
.ledger-row > div { display: grid; gap: 4px; }
.ledger-row strong { font-weight: 650; }
.ledger-row:hover .card-link { color: var(--color-brand); }
.ledger-meta { display: flex; flex-wrap: wrap; gap: 2px 12px; align-items: baseline; }
.ledger-row time, .ledger-amount span, .ledger-meta {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}
.ledger-meta .action-link { font-size: inherit; font-weight: 500; }
.ledger-amount { text-align: right; }
.income { color: var(--color-success-text); }
.ledger-pager {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 2px;
  border-top: 1px solid var(--color-divider);
}

@media (max-width: 540px) {
  .wallet-bar { padding: 12px; gap: 10px; }
  .wallet-bar strong { font-size: var(--font-size-xl); }
  .check-in-action { padding-inline: 9px; }
  .ledger-row { font-size: var(--font-size-sm); }
  .ledger-meta { column-gap: 6px; }
}
@media (max-width: 390px) {
  .check-in-action { font-size: var(--font-size-xs); }
  .check-in-action svg { display: none; }
  .ledger-row time, .ledger-amount span, .ledger-meta, .check-in li { font-size: 0.6875rem; }
}
</style>
