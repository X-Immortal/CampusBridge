import { uuid } from './uuid'
import * as sample from './fixtures'
import test from 'node:test'
import assert from 'node:assert/strict'
import type { TaskDetailView } from '../../entry/src/main/ets/business/api'
import { taskHistory } from '../../entry/src/main/ets/tasks/history'

const task: TaskDetailView = {
  ...sample.taskDetail, history: [
    { ...sample.taskHistory, id: uuid(1), eventType: 'CREATED', toStatus: 'PENDING_REVIEW' },
    { ...sample.taskHistory, id: uuid(2), eventType: 'APPROVED', toStatus: 'OPEN' },
    { ...sample.taskHistory, id: uuid(3), eventType: 'DIRECT_ACCEPTED', toStatus: 'IN_PROGRESS' },
    { ...sample.taskHistory, id: uuid(4), eventType: 'NEGOTIATION_REQUESTED', toStatus: 'IN_PROGRESS', negotiationId: uuid(1), note: '临时改期' },
    { ...sample.taskHistory, id: uuid(5), eventType: 'NEGOTIATION_REJECTED', toStatus: 'IN_PROGRESS', negotiationId: uuid(1), note: '已出发' },
    { ...sample.taskHistory, id: uuid(6), eventType: 'NEGOTIATION_REQUESTED', toStatus: 'IN_PROGRESS', negotiationId: uuid(2), note: '活动已取消' },
    { ...sample.taskHistory, id: uuid(7), eventType: 'NEGOTIATION_EXPIRED', toStatus: 'IN_PROGRESS', negotiationId: uuid(2), note: 'SUBMITTED' },
    { ...sample.taskHistory, id: uuid(8), eventType: 'PROOF_SUBMITTED', toStatus: 'PENDING_CONFIRMATION' }
  ],
  negotiations: [
    { ...sample.negotiation, id: uuid(2), reason: '活动已取消', status: 'EXPIRED', expiryReason: 'SUBMITTED' },
    { ...sample.negotiation, id: uuid(1), reason: '临时改期', status: 'REJECTED', rejectionReason: '已出发' }
  ]
}

test('任务进度默认展示最近四条，协商原因和答复在同一时间线只出现一次', () => {
  const { earlier, rows } = taskHistory(task, false)
  assert.equal(earlier, 4)
  assert.deepEqual(rows.map(row => row.id), [uuid(5), uuid(6), uuid(7), uuid(8)])
  assert.equal(rows[0].detail, '取消原因 · 临时改期\n拒绝理由 · 已出发')
  assert.equal(rows[1].detail, '活动已取消')
  assert.equal(rows[2].detail, '接单人已提交完成说明')
  assert.equal(taskHistory(task, true).rows[4].detail, '拒绝理由 · 已出发')
})

test('从协商通知进入时展示完整进度，只定位对应答复', () => {
  const { earlier, rows } = taskHistory(task, false, uuid(1))
  assert.equal(earlier, 0)
  assert.equal(rows[0].title, '提交审核')
  assert.deepEqual(rows.filter(row => row.negotiationId === uuid(1)).map(row => row.id), [uuid(5)])
  assert.equal(taskHistory(task, false, uuid(90)).earlier, 4)
})

test('进度只转换系统写入的原因代码，保留用户输入和双方约定的期限变化', () => {
  const { rows, earlier } = taskHistory({ ...sample.taskDetail, history: [
    { ...sample.taskHistory, eventType: 'NEGOTIATION_EXPIRED', toStatus: 'IN_PROGRESS', note: 'TIMEOUT' },
    { ...sample.taskHistory, eventType: 'DISPUTE_OPENED', toStatus: 'DISPUTED', note: 'TIMEOUT' },
    { ...sample.taskHistory, eventType: 'DISPUTE_RESOLVED', toStatus: 'CANCELLED', note: 'NO_FAULT_RELEASE' },
    { ...sample.taskHistory, eventType: 'EXTENDED', toStatus: 'IN_PROGRESS', originalDeadline: '2026-12-25T12:00:00',
      newDeadline: '2026-12-26T13:00:00', note: '发布人延长了交付期限' },
    { ...sample.taskHistory, eventType: 'CANCELLED', toStatus: 'CANCELLED', note: 'DELIVERY_TIMEOUT' }
  ] }, false)
  assert.equal(earlier, 0)
  assert.deepEqual(rows.map(row => row.detail), ['超过答复期限', 'TIMEOUT', '平台判定双方无过错',
    '交付截止由 2026-12-25 12:00 改为 2026-12-26 13:00', '交付超时'])
})
