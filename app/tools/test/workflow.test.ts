import { uuid } from './uuid'
import * as sample from './fixtures'
import test from 'node:test'
import assert from 'node:assert/strict'
import type { TaskDetailView } from '../../entry/src/main/ets/business/api'
import { upload, maxFileSize } from '../../entry/src/main/ets/business/images'
import { Operation, canExtend, checkResponse, disputePause, materials, execute, negotiationActions, operations, primary, settlement, stage, timing, warning } from '../../entry/src/main/ets/tasks/workflow'
import type { Services } from '../../entry/src/main/ets/business/session'

const now = Date.parse('2026-12-26T00:00:00Z')
const task: TaskDetailView = { ...sample.taskDetail,
  id: uuid(5), requesterId: uuid(2), providerId: uuid(3), myRole: 'REQUESTER', status: 'IN_PROGRESS',
  createdAt: '2026-12-25T08:00:00', deliveryDeadline: '2026-12-26T07:00:00', cancellationAt: '2026-12-27T07:00:00'
}
const form = { text: '', rating: 0, pictures: 0, deadline: '' }

test('进入逾期宽限期后仍允许交付，按角色和协商状态区分入口', () => {
  assert.deepEqual(operations(task, '', false, now), [])
  assert.deepEqual(operations(task, uuid(3), false, now), [])
  const provider: TaskDetailView = { ...task, myRole: 'PROVIDER' }
  assert.ok(operations(provider, uuid(3), false, now).includes(Operation.Deliver))
  assert.equal(operations(provider, uuid(3), false, now + 86400000).length, 0)
  const negotiating: TaskDetailView = { ...task,
    negotiations: [{ ...sample.negotiation, id: uuid(8), initiatorId: uuid(3), status: 'PENDING', expiresAt: '2026-12-26T09:00:00' }] }
  const actions = operations(negotiating, uuid(2), false, now)
  assert.ok(actions.includes(Operation.Decline) && actions.includes(Operation.Agree))
  assert.ok(!actions.includes(Operation.Release) && !actions.includes(Operation.Deliver))
  assert.ok(operations({ ...negotiating, myRole: 'PROVIDER' }, uuid(3), false, now).includes(Operation.Withdraw))
  assert.ok(operations(negotiating, uuid(2), false, now + 3600000).includes(Operation.Release))
})

test('延期上限按选择器可选的最后一分钟计算，过期后不能选择更早的时间', () => {
  const latest = '2027-01-24T08:00:00'
  const owner = { ...task, createdAt: '2026-12-25T08:00:42', deliveryDeadline: '2027-01-24T07:59:59' }
  assert.equal(canExtend(owner, now), true)
  assert.equal(canExtend({ ...owner, myRole: 'PROVIDER' }, now), false)
  assert.equal(canExtend({ ...owner, deliveryDeadline: latest }, now), false)
  assert.equal(canExtend(owner, Date.parse(latest + '+08:00')), false)
  assert.equal(checkResponse(owner, Operation.Extend, { ...form, deadline: latest }, now), '')
  assert.match(checkResponse(owner, Operation.Extend, { ...form, deadline: '2027-01-24T08:01:00' }, now), /30 天/)
  assert.match(warning({ ...owner, rewardType: 'ONLINE' }, Operation.Release), /冻结积分退还/)
  assert.doesNotMatch(warning({ ...owner, rewardType: 'FREE' }, Operation.Release), /积分/)
})

test('验收指向当前凭证，退回两次后不再允许补交', async () => {
  const review: TaskDetailView = { ...task, status: 'PENDING_CONFIRMATION', autoConfirmAt: '2026-12-27T08:00:00',
    submissions: [{ proof: { ...sample.completionProof, id: uuid(13) }, attachments: [] }, { proof: { ...sample.completionProof, id: uuid(9), rejectedAt: '2026-12-25T10:00:00' }, attachments: [] }] }
  assert.ok(operations(review, uuid(2), false, now).includes(Operation.Reject))
  assert.match(warning(review, Operation.Reject, now), /还可退回 1 次/)
  const mock = {
    tasks: { confirmCompletion(id: string, body: object) {
      assert.equal(id, uuid(5))
      assert.deepEqual(body, { proofId: uuid(13) })
    } }
  } as unknown as Services
  await execute(mock, review, Operation.Confirm, form, [])
  review.submissions?.push({ proof: { ...sample.completionProof, id: uuid(8) }, attachments: [] })
  assert.deepEqual(operations(review, uuid(2), false, now), [Operation.Confirm, Operation.Dispute])
  assert.deepEqual(operations(review, uuid(2), false, now + 86400000), [])
})

test('交付说明必填，低分评价必须有理由，纯图片可用于争议补证', () => {
  assert.ok(checkResponse(task, Operation.Deliver, { ...form, pictures: 1 }))
  assert.equal(checkResponse(task, Operation.Evidence, { ...form, pictures: 1 }), '')
  assert.ok(checkResponse(task, Operation.Review, { ...form, rating: 2 }))
  assert.equal(checkResponse(task, Operation.Review, { ...form, rating: 3 }), '')
  assert.ok(checkResponse(task, Operation.Extend, { ...form, deadline: '2027-02-01T08:00:00' }, now))
  assert.deepEqual(operations({ ...task, status: 'COMPLETED' }, uuid(2), true), [])
})

test('图片上传按文件内容设置媒体类型，限制体积', () => {
  const png = new Uint8Array([137, 80, 78, 71, 13, 10, 26, 10])
  assert.equal(upload(png.buffer, 1).type, 'image/png')
  assert.throws(() => upload(new ArrayBuffer(2), 1), /PNG/)
  assert.throws(() => upload(new ArrayBuffer(maxFileSize + 1), 1), /5 MB/)
})

test('等待验收时按角色分配主操作，争议入口始终放在更多里', () => {
  const waiting: TaskDetailView = { ...task, status: 'PENDING_CONFIRMATION',
    autoConfirmAt: '2026-12-27T08:00:00', submissions: [{ proof: { ...sample.completionProof, id: uuid(8), submittedAt: '2026-12-26T07:03:00' }, attachments: [] }] }
  assert.equal(stage(waiting, uuid(2), now), '待我验收')
  assert.equal(timing(waiting, uuid(2), now), '今天 07:03 提交')
  assert.deepEqual(primary(operations(waiting, uuid(2), false, now)), [Operation.Reject, Operation.Confirm])
  const other: TaskDetailView = { ...waiting, myRole: 'PROVIDER' }
  assert.equal(stage(other, uuid(3), now), '等待对方确认')
  assert.deepEqual(operations(other, uuid(3), false, now), [Operation.Dispute])
  assert.deepEqual(primary([Operation.Dispute]), [])
  assert.deepEqual(primary(operations(waiting, uuid(2), false, now + 86400000)), [])
  assert.equal(stage(waiting, uuid(2), now + 86400000), '正在自动验收')
})

test('取消协商优先显示答复期限，已结算任务按收支方向提示', () => {
  const negotiation: TaskDetailView = { ...task, negotiations: [
    { ...sample.negotiation, status: 'PENDING', initiatorId: uuid(3), expiresAt: '2026-12-27T11:00:00' }
  ] }
  assert.equal(stage(negotiation, uuid(2), now), '待处理取消申请')
  assert.equal(timing(negotiation, uuid(2), now), '明天 07:00 前答复')
  const response = operations(negotiation, uuid(2), false, now)
  assert.deepEqual(negotiationActions(response), [Operation.Decline, Operation.Agree])
  assert.deepEqual(primary(response), [])
  const provider = { ...negotiation, myRole: 'PROVIDER' as const }
  assert.deepEqual(negotiationActions(operations(provider, uuid(3), false, now)), [Operation.Withdraw])
  const request = { ...provider, negotiations: [{ ...negotiation.negotiations![0], initiatorId: uuid(2) }] }
  const pendingResponse = operations(request, uuid(3), false, now)
  assert.deepEqual(negotiationActions(pendingResponse), [Operation.Decline, Operation.Agree])
  assert.deepEqual(primary(pendingResponse), [Operation.Deliver])
  assert.equal(timing(task, uuid(2), now), '明天 07:00 自动取消')
  const paid: TaskDetailView = { ...task, rewardType: 'ONLINE', rewardAmount: 8, escrowStatus: 'SETTLED' }
  assert.equal(settlement(paid), '已向接单人支付 8 积分')
  assert.equal(settlement({ ...paid, myRole: 'PROVIDER' }), '已收到 8 积分')
  assert.equal(settlement({ ...paid, escrowStatus: 'REFUNDED' }), '8 积分已退回你的账户')
  assert.equal(settlement({ ...paid, myRole: null }), '')
})

test('按提交人、时间与说明归并争议材料，分别保留纯文字、同批配图与申请附图', () => {
  const early = '2026-12-26T07:05:00'
  const late = '2026-12-26T07:06:00'
  const items = materials({
    dispute: sample.taskDispute, submissions: [], evidenceVersion: 3,
    history: [
      { ...sample.taskHistory, toStatus: 'DISPUTED', eventType: 'DISPUTE_OPENED', operatorId: uuid(2), createdAt: early, note: '说明问题' },
      { ...sample.taskHistory, toStatus: 'DISPUTED', eventType: 'DISPUTE_EVIDENCE_ADDED', operatorId: uuid(3), createdAt: late, note: '补充说明' },
      { ...sample.taskHistory, toStatus: 'DISPUTED', eventType: 'DISPUTE_EVIDENCE_ADDED', operatorId: uuid(2), createdAt: late, note: '补充说明' }
    ],
    images: [
      { uploaderId: uuid(2), createdAt: early, note: null, file: { ...sample.file, id: uuid(100) } },
      { uploaderId: uuid(2), createdAt: late, file: { ...sample.file, id: uuid(101) }, note: '补充说明' },
      { uploaderId: uuid(2), createdAt: late, file: { ...sample.file, id: uuid(102) }, note: '补充说明' }
    ]
  })
  assert.equal(items.length, 3)
  assert.deepEqual(items.map(item => [item.user, item.note, item.files]), [
    [uuid(3), '补充说明', []], [uuid(2), '补充说明', [uuid(101), uuid(102)]], [uuid(2), undefined, [uuid(100)]]
  ])
})

test('申请介入按当前阶段说明暂停项、待答复的取消申请和积分', () => {
  assert.match(warning({ ...task, negotiations: [{ ...sample.negotiation, status: 'PENDING', expiresAt: task.cancellationAt! }] },
    Operation.Dispute, now), /取消申请将失效。处理期间暂停自动取消。/)
  assert.equal(disputePause({ ...task, status: 'PENDING_CONFIRMATION', rewardType: 'ONLINE' }), '处理期间暂停自动验收和积分结算。')
  assert.equal(disputePause({ ...task, status: 'DISPUTED', submissions: [{ proof: { ...sample.completionProof, id: uuid(54) }, attachments: [] }] }), '处理期间暂停自动验收。')
  assert.equal(disputePause({ ...task, status: 'DISPUTED', submissions: [{ proof: { ...sample.completionProof, rejectedAt: '2026-12-26T07:04:00' }, attachments: [] }] }),
    '处理期间暂停自动取消。')
})
