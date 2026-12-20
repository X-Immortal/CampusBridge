import assert from 'node:assert/strict'
import { it } from 'node:test'
import { pointEntry } from '@/composables/points'
import { checkInCalendar } from '@/composables/presentation'

it('签到日历按北京时间跨年，包含今天和六天前，断签不清空记录', () => {
  const days = checkInCalendar(['2027-01-01', '2026-12-29', '2026-12-26'], Date.parse('2026-12-31T16:00:00Z'))
  assert.deepEqual(days.map(day => day.date), [
    '2026-12-26', '2026-12-27', '2026-12-28', '2026-12-29', '2026-12-30', '2026-12-31', '2027-01-01'
  ])
  assert.deepEqual(days.map(day => day.checked), [true, false, false, true, false, false, true])
})

it('任务冻结和退回按转移金额展示，退回后仍能核对冻结余额归零', () => {
  assert.deepEqual(pointEntry({
    type: 'ESCROW_FREEZE', balanceDelta: -24, frozenDelta: 24, balanceAfter: 56, frozenAfter: 34
  }), { amount: '24 积分', income: false, after: '可用 56 · 冻结 34' })
  assert.deepEqual(pointEntry({
    type: 'ESCROW_REFUND', balanceDelta: 24, frozenDelta: -24, balanceAfter: 80, frozenAfter: 0
  }), { amount: '24 积分', income: false, after: '可用 80 · 冻结 0' })
})

it('同一笔结算在发布者处展示冻结支付，在接单者处展示到账收入', () => {
  assert.deepEqual(pointEntry({
    type: 'ESCROW_SETTLE', balanceDelta: 0, frozenDelta: -20, balanceAfter: 85, frozenAfter: 0
  }), { amount: '从冻结积分中支付 20 积分', income: false, after: '可用 85 · 冻结 0' })
  assert.deepEqual(pointEntry({
    type: 'ESCROW_SETTLE', balanceDelta: 20, frozenDelta: 0, balanceAfter: 125, frozenAfter: 0
  }), { amount: '+20', income: true, after: '可用 125' })
})

it('签到和首次实名显示奖励，已有冻结额时保留两项余额', () => {
  assert.deepEqual(pointEntry({
    type: 'DAILY_CHECK_IN', balanceDelta: 5, frozenDelta: 0, balanceAfter: 61, frozenAfter: 34
  }), { amount: '+5', income: true, after: '可用 61 · 冻结 34' })
  assert.deepEqual(pointEntry({
    type: 'INITIAL_VERIFICATION', balanceDelta: 100, frozenDelta: 0, balanceAfter: 100, frozenAfter: 0
  }), { amount: '+100', income: true, after: '可用 100' })
})
