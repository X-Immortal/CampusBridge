import { watch } from 'vue'
import { defineStore } from 'pinia'
import { checkIn, getPointAccount } from '@/api/account'
import type { Result } from '@/api/types'
import { announceChange, refreshOnChange, type TabChange } from '@/composables/tabChanges'
import { useAction, useRequest } from '@/composables/useRequest'
import { useSessionStore } from './session'

export function affectsPoints(change: TabChange) {
  return change.kind === 'check-in' || (change.kind === 'task' && change.action !== 'reviewed')
}

export const usePointsStore = defineStore('points', () => {
  const session = useSessionStore()
  const { data: account, error, loading, load, reset } = useRequest<Result<'account'>>()
  const { busy: checkingIn, run } = useAction()
  const reload = () => load(getPointAccount)

  watch(() => session.sessionVersion, () => reset(), { flush: 'sync' })
  refreshOnChange(change => affectsPoints(change) &&
    (change.kind !== 'check-in' || !account.value?.checkedInToday), () => {
    if (account.value || loading.value || error.value) void reload()
  })

  async function dailyCheckIn() {
    if (!account.value || account.value.checkedInToday) return
    const version = session.sessionVersion
    await run(async () => {
      const updated = await checkIn()
      if (version !== session.sessionVersion) return
      // 签到前发出的余额查询不能覆盖这次签到返回的账户。
      reset(updated)
      announceChange({ kind: 'check-in' })
    })
  }

  return { account, error, loading, checkingIn, reload, dailyCheckIn }
})
