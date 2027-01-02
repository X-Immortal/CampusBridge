import type { PointTransactionView } from '../business/api'
import { localTime } from '../business/format'

export interface CheckInDay {
  date: string
  checked: boolean
}

export interface LedgerEntry {
  id: string
  taskId?: string
  title: string
  amount: string
  income: boolean
  after: string
  createdAt?: string
}

const labels = {
  INITIAL_VERIFICATION: '首次实名', DAILY_CHECK_IN: '每日签到', ESCROW_FREEZE: '冻结任务报酬',
  ESCROW_SETTLE: '任务结算', ESCROW_REFUND: '任务报酬已退回'
}

export function calendar(checked: string[] = [], now = Date.now()): CheckInDay[] {
  return Array.from({ length: 7 }, (_, i) => {
    const date = localTime(now - (6 - i) * 86400000).slice(0, 10)
    return { date, checked: checked.includes(date) }
  })
}

export function transaction(item: PointTransactionView): LedgerEntry {
  const { type, balanceDelta, frozenDelta, balanceAfter, frozenAfter } = item
  const after = []
  if (balanceAfter != null) after.push('可用 ' + balanceAfter)
  if (frozenAfter != null && (frozenAfter || frozenDelta)) after.push('冻结 ' + frozenAfter)
  let amount: string
  let income = false
  if (type === 'ESCROW_FREEZE' || type === 'ESCROW_REFUND') {
    const moved = frozenDelta ?? balanceDelta
    amount = moved == null ? '—' : Math.abs(moved) + ' 积分'
  } else if (type === 'ESCROW_SETTLE' && frozenDelta != null && frozenDelta < 0) {
    amount = '从冻结积分中支付 ' + -frozenDelta + ' 积分'
  } else {
    income = balanceDelta != null && balanceDelta > 0
    amount = income ? '+' + balanceDelta : String(balanceDelta ?? '—')
  }
  return {
    id: item.id ?? '', taskId: item.bizType === 'TASK' ? item.bizId ?? undefined : undefined,
    title: type ? labels[type] : '积分变动', amount, income,
    after: after.join(' · '), createdAt: item.createdAt
  }
}
