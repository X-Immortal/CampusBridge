<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowUpRight, Check } from '@lucide/vue'
import { checkIn, getPointAccount } from '@/api/account'
import type { Result } from '@/api/types'
import { useAction, useRequest } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'

/** 发现页右栏的签到块：连续天数、最近七天和今天能不能签，一屏内说完。 */
const session = useSessionStore()
const router = useRouter()
const route = useRoute()
const { data: account, loading, load } = useRequest<Result<'account'>>()
const { busy, run } = useAction()

watch(() => session.identity?.id, id => {
  account.value = undefined
  if (id) void load(getPointAccount)
}, { immediate: true })

const checkedIn = computed(() => Boolean(account.value?.checkedInToday))
const streak = computed(() => account.value?.streakDays ?? 0)
const balance = computed(() => account.value?.balance ?? 0)

const dayKey = new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit'
})
const weekDay = new Intl.DateTimeFormat('zh-CN', { timeZone: 'Asia/Shanghai', weekday: 'short' })

const days = computed(() => {
  const done = new Set(account.value?.recentCheckInDates ?? [])
  const now = Date.now()
  return Array.from({ length: 7 }, (_, index) => {
    const date = new Date(now - (6 - index) * 86_400_000)
    const key = dayKey.format(date)
    return { key, done: done.has(key), label: weekDay.format(date).replace('周', '') }
  })
})

async function sign() {
  if (!session.identity) {
    if (router.hasRoute('login')) void router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  if (checkedIn.value || busy.value) return
  await run(async () => { account.value = await checkIn() }, '签到成功，积分 +5')
}
</script>

<template>
  <section class="checkin" aria-label="每日签到">
    <header class="checkin__head">
      <h2>每日签到</h2>
      <router-link v-if="session.identity" class="checkin__link" :to="{ name: 'points' }">
        {{ balance }} 积分 <ArrowUpRight :size="13" aria-hidden="true" />
      </router-link>
    </header>

    <template v-if="session.identity">
      <p class="checkin__streak">
        <template v-if="streak > 0">
          已连续签到 <strong class="tabular">{{ streak }}</strong> 天
        </template>
        <template v-else>今天开始，连续签到攒积分</template>
      </p>

      <ol class="checkin__days" aria-label="最近七天签到情况">
        <li v-for="day in days" :key="day.key" :class="{ 'is-done': day.done }">
          <span class="checkin__dot">
            <Check v-if="day.done" :size="11" aria-hidden="true" />
          </span>
          <small>{{ day.label }}</small>
        </li>
      </ol>

      <button type="button" class="checkin__button" :class="{ 'is-done': checkedIn }" :disabled="checkedIn || busy" @click="sign">
        {{ checkedIn ? '今天已签到' : loading ? '读取中…' : '签到领 5 积分' }}
      </button>
    </template>

    <template v-else>
      <p class="checkin__streak">登录后每天签到可领 5 积分，连续签到不中断。</p>
      <router-link class="checkin__button" :to="{ name: 'login', query: { redirect: route.fullPath } }">去登录</router-link>
    </template>
  </section>
</template>

<style scoped>
.checkin {
  display: grid;
  gap: 12px;
  padding: 16px 16px 18px;
  border-radius: var(--radius-card);
  background:
    radial-gradient(120% 90% at 100% 0%, color-mix(in srgb, var(--color-brand) 16%, transparent) 0%, transparent 62%),
    var(--color-surface-hover);
}

.checkin__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.checkin__head h2 {
  margin: 0;
  font-size: var(--font-size-sm);
  font-weight: 700;
  color: var(--color-text);
}

.checkin__link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  color: var(--color-brand);
}

.checkin__streak {
  margin: 0;
  font-size: var(--font-size-xs);
  line-height: 1.6;
  color: var(--color-text-secondary);
}

.checkin__streak strong {
  font-size: 1.15rem;
  color: var(--color-brand);
  margin-inline: 2px;
}

.checkin__days {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 4px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.checkin__days li {
  display: grid;
  justify-items: center;
  gap: 3px;
}

.checkin__dot {
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  border: 1px dashed var(--color-border);
  color: var(--color-text-on-primary);
}

.checkin__days li.is-done .checkin__dot {
  border: 0;
  background: var(--color-brand);
}

.checkin__days small {
  font-size: 0.66rem;
  color: var(--color-text-muted);
}

.checkin__button {
  display: grid;
  place-items: center;
  height: var(--control-height);
  border: 0;
  border-radius: var(--radius-control);
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  font-size: var(--font-size-sm);
  font-weight: 600;
  text-align: center;
  transition: background-color var(--transition-fast), color var(--transition-fast);
}

.checkin__button:hover:not(:disabled) {
  background: var(--color-brand-hover);
}

.checkin__button.is-done {
  background: color-mix(in srgb, var(--color-brand) 12%, transparent);
  color: var(--color-brand);
}
</style>
