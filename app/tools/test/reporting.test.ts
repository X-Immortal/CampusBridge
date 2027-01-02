import { uuid } from './uuid'
import * as sample from './fixtures'
import assert from 'node:assert/strict'
import test from 'node:test'
import { reasons, report, source, verdict } from '../../entry/src/main/ets/moderation/reporting'

test('举报保留目标类型、预置或自填原因，拒绝空白说明', () => {
  assert.equal(typeof report('TASK', uuid(7), 0, '', '  '), 'string')
  assert.equal(typeof report('REPLY', uuid(4), 3, '', '评论问题'), 'string')
  assert.deepEqual(report('MESSAGE', uuid(8), 0, '', '  私信内容  '),
    { targetType: 'MESSAGE', targetId: uuid(8), reason: reasons[0], description: '私信内容' })
  assert.deepEqual(report('POST', uuid(19), 3, '其他问题', '  内容有误 '),
    { targetType: 'POST', targetId: uuid(19), reason: '其他问题', description: '内容有误' })
})

test('举报记录仅链接可定位的原始对象，区分举报人与被处理人', () => {
  assert.equal(source({ ...sample.myReport, targetType: 'POST', targetId: uuid(7), status: 'PUNISHED' }), '')
  assert.equal(source({ ...sample.myReport, targetType: 'POST', targetId: uuid(7), status: 'DISMISSED' }), '查看原帖')
  assert.equal(source({ ...sample.myReport, targetType: 'REPLY', targetId: uuid(7) }), '')
  assert.equal(source({ ...sample.myReport, targetType: 'MESSAGE', targetId: uuid(7) }), '')
  assert.equal(verdict({ ...sample.reportDecision, targetUserId: uuid(3), accountDisabled: true }, uuid(3)), '你的账号已被封禁')
  assert.equal(verdict({ ...sample.reportDecision, targetUserId: uuid(3), severity: 'MODERATE', decisionNote: '已处理' }, uuid(6)), '一般违规 · 已处理')
})
