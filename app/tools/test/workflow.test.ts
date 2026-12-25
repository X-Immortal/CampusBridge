import test from 'node:test'
import assert from 'node:assert/strict'
import type { TaskDetailView } from '../../entry/src/main/ets/business/api'
import { upload, maxFileSize } from '../../entry/src/main/ets/business/images'
import { Operation, checkResponse, execute, operations, warning } from '../../entry/src/main/ets/tasks/workflow'
import type { Services } from '../../entry/src/main/ets/business/session'

const now = Date.parse('2026-12-26T00:00:00Z')
const task: TaskDetailView = {
  id: 5, requesterId: 2, providerId: 3, myRole: 'REQUESTER', status: 'IN_PROGRESS',
  createdAt: '2026-12-25T08:00:00', deliveryDeadline: '2026-12-26T07:00:00', cancellationAt: '2026-12-27T07:00:00'
}
const form = { text: '', rating: 0, pictures: 0, deadline: '' }

test('进入逾期宽限期后仍允许交付，按角色和协商状态区分入口', () => {
  assert.deepEqual(operations(task, 0, false, now), [])
  assert.deepEqual(operations(task, 3, false, now), [])
  const provider: TaskDetailView = { ...task, myRole: 'PROVIDER' }
  assert.ok(operations(provider, 3, false, now).includes(Operation.Deliver))
  assert.equal(operations(provider, 3, false, now + 86400000).length, 0)
  const negotiating: TaskDetailView = { ...task,
    negotiations: [{ id: 8, initiatorId: 3, status: 'PENDING', expiresAt: '2026-12-26T09:00:00' }] }
  const actions = operations(negotiating, 2, false, now)
  assert.ok(actions.includes(Operation.Decline) && actions.includes(Operation.Agree))
  assert.ok(!actions.includes(Operation.Release) && !actions.includes(Operation.Deliver))
  assert.ok(operations({ ...negotiating, myRole: 'PROVIDER' }, 3, false, now).includes(Operation.Withdraw))
  assert.ok(operations(negotiating, 2, false, now + 3600000).includes(Operation.Release))
})

test('验收指向当前凭证，退回两次后不再允许补交', async () => {
  const review: TaskDetailView = { ...task, status: 'PENDING_CONFIRMATION', autoConfirmAt: '2026-12-27T08:00:00',
    submissions: [{ proof: { id: 13 } }, { proof: { id: 9, rejectedAt: '2026-12-25T10:00:00' } }] }
  assert.ok(operations(review, 2, false, now).includes(Operation.Reject))
  assert.match(warning(review, Operation.Reject, now), /还可退回 1 次/)
  const mock = {
    tasks: { confirmCompletion(id: number, body: object) {
      assert.equal(id, 5)
      assert.deepEqual(body, { proofId: 13 })
    } }
  } as unknown as Services
  await execute(mock, review, Operation.Confirm, form, [])
  review.submissions?.push({ proof: { id: 8 } })
  assert.deepEqual(operations(review, 2, false, now), [Operation.Confirm, Operation.Dispute])
  assert.deepEqual(operations(review, 2, false, now + 86400000), [])
})

test('交付说明必填，低分评价必须有理由，纯图片可用于争议补证', () => {
  assert.ok(checkResponse(task, Operation.Deliver, { ...form, pictures: 1 }))
  assert.equal(checkResponse(task, Operation.Evidence, { ...form, pictures: 1 }), '')
  assert.ok(checkResponse(task, Operation.Review, { ...form, rating: 2 }))
  assert.equal(checkResponse(task, Operation.Review, { ...form, rating: 3 }), '')
  assert.ok(checkResponse(task, Operation.Extend, { ...form, deadline: '2027-02-01T08:00:00' }, now))
  assert.deepEqual(operations({ ...task, status: 'COMPLETED' }, 2, true), [])
})

test('图片上传按文件内容设置媒体类型，限制体积', () => {
  const png = new Uint8Array([137, 80, 78, 71, 13, 10, 26, 10])
  assert.equal(upload(png.buffer, 1).type, 'image/png')
  assert.throws(() => upload(new ArrayBuffer(2), 1), /PNG/)
  assert.throws(() => upload(new ArrayBuffer(maxFileSize + 1), 1), /5 MB/)
})
