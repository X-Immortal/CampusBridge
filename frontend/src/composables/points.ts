import type { Schema } from '@/api/types'

export function pointEntry(row: Pick<Schema<'PointTransactionView'>, 'type' | 'balanceDelta' | 'frozenDelta' | 'balanceAfter' | 'frozenAfter'>) {
  const { type, balanceDelta, frozenDelta, balanceAfter, frozenAfter } = row
  const balances = []
  if (balanceAfter != null) balances.push(`可用 ${balanceAfter}`)
  if (frozenAfter != null && (frozenAfter || frozenDelta)) balances.push(`冻结 ${frozenAfter}`)
  const after = balances.join(' · ')

  if (type === 'ESCROW_FREEZE' || type === 'ESCROW_REFUND') {
    const moved = frozenDelta ?? balanceDelta
    return { amount: moved == null ? '—' : `${Math.abs(moved)} 积分`, income: false, after }
  }
  if (type === 'ESCROW_SETTLE' && frozenDelta != null && frozenDelta < 0) {
    return { amount: `从冻结积分中支付 ${-frozenDelta} 积分`, income: false, after }
  }
  const income = balanceDelta != null && balanceDelta > 0
  return { amount: income ? `+${balanceDelta}` : String(balanceDelta ?? '—'), income, after }
}
