import { uuid } from './uuid'
import * as sample from './fixtures'
import { mergeProfile, profileError, profileFields, updateProfile } from '../../entry/src/main/ets/account/profileForm'
import assert from 'node:assert/strict'
import test from 'node:test'
import { calendar, transaction } from '../../entry/src/main/ets/account/ledger'

test('签到日历按北京时间排列七天，能跨月份和年份', () => {
  const days = calendar(['2026-12-29', '2027-01-01'], Date.parse('2026-12-31T16:05Z'))
  assert.equal(days.at(0)?.date, '2026-12-26')
  assert.equal(days.at(-1)?.date, '2027-01-01')
  assert.deepEqual(days.filter(d => d.checked).map(d => d.date), ['2026-12-29', '2027-01-01'])
})

test('积分流水区分内部冻结、支付和收入，只有任务流水允许打开任务', () => {
  const freeze = transaction({ ...sample.pointTransaction, type: 'ESCROW_FREEZE', balanceDelta: -8, frozenDelta: 8, balanceAfter: 20, frozenAfter: 8 })
  assert.equal(freeze.amount, '8 积分')
  assert.equal(freeze.after, '可用 20 · 冻结 8')
  assert.ok(!transaction({ ...sample.pointTransaction, type: 'ESCROW_REFUND', balanceDelta: 8, frozenDelta: -8 }).income)
  const cost = transaction({ ...sample.pointTransaction, type: 'ESCROW_SETTLE', frozenDelta: -8, balanceDelta: 0, frozenAfter: 0,
    balanceAfter: 20, bizType: 'TASK', bizId: uuid(17) })
  assert.equal(cost.amount, '从冻结积分中支付 8 积分')
  assert.equal(cost.taskId, uuid(17))
  assert.equal(cost.after, '可用 20 · 冻结 0')
  assert.equal(transaction({ ...sample.pointTransaction, type: 'ESCROW_SETTLE', balanceDelta: 8 }).amount, '+8')
  assert.equal(transaction({ ...sample.pointTransaction, type: 'DAILY_CHECK_IN', balanceDelta: 5, bizType: 'CHECK_IN', bizId: uuid(11) }).taskId, undefined)
})

test('保存资料时保留其他设备更新，只有同一字段修改为不同内容才需要选择', () => {
  const base = profileFields({ ...sample.userProfile, nickname: '同学', college: '软件学院', skillTags: ['前端'] })
  const draft = { ...base, nickname: '新名字', interestTags: ['摄影'] }
  const current = { ...base, college: '文学院', nickname: '另外的名字', interestTags: ['摄影'] }
  const merged = mergeProfile(base, draft, current)
  assert.deepEqual(merged.conflicts, ['昵称'])
  assert.equal(merged.values.college, '文学院')
  assert.equal(merged.values.nickname, '新名字')
  assert.deepEqual(mergeProfile(current, merged.values, current).conflicts, [])
  assert.deepEqual(base.skillTags, ['前端'])
  assert.equal(updateProfile(base).campus, undefined)
  assert.ok(profileError({ ...draft, nickname: ' ' }))
  assert.ok(profileError({ ...draft, skillTags: ['a'.repeat(31)] }))
})
