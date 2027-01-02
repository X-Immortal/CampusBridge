import { uuid } from './uuid'
import * as sample from './fixtures'
import { localTime } from '../../entry/src/main/ets/business/format'
import assert from 'node:assert/strict'
import test from 'node:test'
import { draft, draftGaps, edit, editable, fromTask, publication, update, validation } from '../../entry/src/main/ets/tasks/form'
import type { TaskDetailView, TasksApi } from '../../entry/src/main/ets/business/api'
import { Board, latestRecords, sortLabels, statusLabels, todo } from '../../entry/src/main/ets/tasks/records'

const now = Date.parse('2026-12-25T16:00:00Z')
const hour = 3600000
const input = {
  category: 'TUTORING', title: '  讨论微积分题  ', description: '核对解题思路', completionStandard: '理解推导过程',
  campus: '仙林', location: '图书馆', rewardType: 'ONLINE', rewardAmount: '12',
  deadline: localTime(now + 2 * hour), deliveryDeadline: localTime(now + 5 * hour)
}

test('未填写的草稿字段返回 null，恢复编辑时保留空白与未选状态', () => {
  const fields = fromTask(sample.taskDraft)
  assert.equal(fields.title, '')
  assert.equal(fields.rewardAmount, '')
  assert.equal(fields.matchingMode, undefined)
  assert.equal(publication(draft(fields)), undefined)
})

test('草稿允许保留不完整内容，发布请求必须补齐必填字段', () => {
  const partial = draft({ title: '明天讨论' })
  assert.equal(validation(partial, true), undefined)
  assert.equal(publication(partial), undefined)
  assert.deepEqual(validation(partial, false), { field: 'category', message: '请选择任务类型' })
  const data = publication(draft(input))
  assert.ok(data)
  assert.equal(data.title, '讨论微积分题')
  assert.equal(data.rewardAmount, 12)
  assert.equal(data.matchingMode, 'APPLICATION')
  assert.equal(edit(data, 3).termsVersion, 3)
  assert.equal(update(input, { category: 'ERRAND' }).matchingMode, 'DIRECT_ACCEPT')
})

test('补充草稿按当前内容和北京时间列出缺项，已过期或早于招募的时间也须调整', () => {
  const data = draft(input)
  assert.deepEqual(draftGaps(data, now), [])
  assert.deepEqual(draftGaps(data, now + 6 * hour), ['招募截止', '交付截止'])
  assert.deepEqual(draftGaps({ ...data, deliveryDeadline: data.deadline, rewardAmount: undefined }, now),
    ['交付截止', '任务报酬'])
  assert.deepEqual(draftGaps({ ...data, title: ' ', campus: undefined, rewardType: 'OFFLINE' }, now),
    ['标题', '校区', '任务报酬'])
  assert.deepEqual(draftGaps({ ...data, rewardType: 'FREE', routeHint: '本人备注' }, now), [])
})

test('核对时指向需要修改的表单项，草稿只提示错误金额', () => {
  const data = draft(input)
  const target = (changes: Partial<typeof data>) =>
    validation({ ...data, ...changes }, false, 12, undefined, now)?.field
  assert.equal(target({ description: '', campus: undefined }), 'description')
  assert.equal(target({ campus: undefined }), 'campus')
  assert.equal(target({ deliveryDeadline: data.deadline }), 'deliveryDeadline')
  assert.equal(target({ rewardType: 'OFFLINE' }), 'rewardDescription')
  assert.equal(target({ rewardAmount: 13 }), 'rewardAmount')
  assert.equal(validation({ ...data, rewardAmount: 0 }, true)?.field, 'rewardAmount')
})

test('正式发布校验余额、报酬和时间边界，重发清空原期限', () => {
  const data = draft(input)
  const check = (changes: Partial<typeof data>, balance = 12) =>
    validation({ ...data, ...changes }, false, balance, undefined, now)?.message ?? ''
  assert.equal(data.deadline, '2026-12-26T02:00:00')
  assert.equal(check({}), '')
  assert.match(check({}, 11), /积分不足/)
  assert.match(check({ rewardAmount: 0 }), /正整数/)
  assert.match(check({ rewardType: 'OFFLINE' }), /线下报酬/)
  assert.match(check({ deadline: localTime(now) }), /未来/)
  assert.match(check({ deliveryDeadline: data.deadline }), /晚于招募/)
  assert.equal(check({ deliveryDeadline: localTime(now + 30 * 24 * hour) }), '')
  assert.match(check({ deliveryDeadline: localTime(now + 30 * 24 * hour + 60000) }), /30 天/)
  const original = { ...data, rewardDescription: '', rewardAmount: 12 }
  assert.equal(fromTask(original, true).deadline, '')
  assert.equal(fromTask(original, true).deliveryDeadline, '')
  assert.equal(fromTask(original).title, data.title)
  assert.equal(draft({ ...input, rewardType: 'FREE' }).rewardAmount, undefined)
})

test('待办条目区分答复、交付、补交、验收和选人截止时间', () => {
  const actions = ['RESPOND', 'SUBMIT', 'RESUBMIT', 'CONFIRM', 'SELECT_PROVIDER'] as const
  assert.deepEqual(actions.map(nextAction => todo({ ...sample.taskOverviewItem, nextAction, deadline: input.deadline, dueAt: input.deadline }).time.split(' ').at(-1)),
    ['前答复', '前交付', '前补交', '自动验收', '停止招募'])
  assert.equal(todo({ ...sample.taskOverviewItem, nextAction: 'SELECT_PROVIDER', candidateCount: 2 }).context, '2 人待选')
  assert.equal(sortLabels(Board.Applications)[0], '最新申请')
  assert.ok(statusLabels(Board.Published).includes('待验收'))
})

test('待办保留实际操作和报酬类型，区分退回提醒和普通的交付备注', () => {
  const expected = todo({ ...sample.taskOverviewItem, nextAction: 'RESPOND', rewardType: 'ONLINE', rewardAmount: 18, deliveryDeadline: input.deadline }, now)
  assert.equal(expected.action, 'RESPOND')
  assert.equal(expected.rewardType, 'ONLINE')
  assert.equal(expected.rewardAmount, 18)
  assert.equal(expected.warning, false)
  const returned = todo({ ...sample.taskOverviewItem, nextAction: 'RESUBMIT', rewardType: 'FREE' }, now)
  assert.equal(returned.rewardType, 'FREE')
  assert.equal(returned.rewardAmount, undefined)
  assert.equal(returned.warning, true)
})

test('任务列表按状态同时保留提交或交付时间及当前操作期限', () => {
  const deliveryDeadline = '2026-12-26T01:00:00'
  const dueAt = '2026-12-27T02:00:00'
  const confirming = todo({ ...sample.taskOverviewItem, nextAction: 'CONFIRM', submittedAt: deliveryDeadline, dueAt, proofId: uuid(12) }, now)
  assert.equal(confirming.note, '今天 01:00 提交')
  assert.equal(confirming.time, '明天 02:00 自动验收')
  assert.equal(confirming.proofId, uuid(12))
  const reply = todo({ ...sample.taskOverviewItem, nextAction: 'RESPOND', deliveryDeadline, dueAt }, now)
  assert.equal(reply.note, '今天 01:00 前交付')
  assert.equal(reply.time, '明天 02:00 前答复')
  assert.equal(todo({ ...sample.taskOverviewItem, nextAction: 'RESUBMIT', deliveryDeadline, dueAt: deliveryDeadline }, now).note, '上次提交已退回')
})

test('没有待办时分别按接单和发布时间取最近一条，没有记录时不生成快捷入口', async () => {
  let available = true
  const api = {
    async listMyTasks(...args: Parameters<TasksApi['listMyTasks']>) {
      const accepted = args[1] === 'PROVIDER'
      assert.deepEqual(args.slice(6), [accepted ? 'NEWEST' : 'CREATED_AT_DESC', 1, 1])
      const task = accepted ? { id: uuid(5), title: '借书', requesterName: '同学甲' } : { id: uuid(3), title: '寻找饭卡' }
      return { data: { data: { items: available ? [task] : [] } } }
    }
  } as unknown as TasksApi
  assert.deepEqual((await latestRecords(api)).map(row => [row.id, row.context]), [[uuid(5), '发布人 同学甲'], [uuid(3), '我发布的']])
  available = false
  assert.deepEqual(await latestRecords(api), [])
})

test('招募任务仅发布人可改，收到有效申请、截止或约定版本无效时停止编辑', () => {
  const task: TaskDetailView = { ...sample.taskDetail, myRole: 'REQUESTER', status: 'OPEN', termsVersion: 1, deadline: input.deadline, candidateCount: 0 }
  assert.equal(editable(task, now), true)
  assert.equal(editable({ ...task, candidateCount: 1 }, now), false)
  assert.equal(editable({ ...task, myRole: null }, now), false)
  assert.equal(editable({ ...task, status: 'PENDING_REVIEW' }, now), false)
  assert.equal(editable({ ...task, termsVersion: 0 }, now), false)
  assert.equal(editable(task, now + 2 * hour), false)
})
