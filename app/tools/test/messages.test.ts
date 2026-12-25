import assert from 'node:assert/strict'
import test from 'node:test'
import { addVisitMarks, divider, highlighted, needsRead, noticeLine } from '../../entry/src/main/ets/messages/presentation'

test('进入通知后保留未查看圆点，服务端已读和本次查看相互独立', () => {
  const marks = new Map<number, boolean>()
  const old = { id: 1, readAt: '2026-12-27' }
  const opened = { id: 2 }
  const recent = { id: 3 }
  marks.set(2, false)
  addVisitMarks(marks, [1, 2])
  assert.equal(highlighted(old, marks), true)
  assert.equal(needsRead(old, marks), false)
  assert.equal(highlighted(opened, marks), false)
  assert.equal(needsRead(opened, marks), false)
  assert.equal(highlighted(recent, marks), true)
  assert.equal(needsRead(recent, marks), true)
  assert.equal(highlighted(old, new Map()), false)
})

test('通知区分直接评论、楼内回复和失效目标，按角色展示验收信息', () => {
  const comment = noticeLine({ type: 'POST_REPLY', actor: { nickname: '同学' }, relatedType: 'POST', relatedId: 1,
    reply: { id: 2, content: '我也需要', parentId: 1, parentContent: '一起去吗', canReply: true } })
  assert.equal(comment.action, '回复了你的评论')
  assert.equal(comment.body, '我也需要')
  assert.equal(comment.link, '回复')
  assert.equal(comment.source, '我：一起去吗')
  assert.equal(noticeLine({ ...comment.notice, targetUnavailable: true }).link, '')
  assert.equal(noticeLine({ type: 'ACCOUNT_ENABLED', relatedType: 'USER', relatedId: 7 }).link, '')
  const task = noticeLine({ type: 'COMPLETION_REJECTED', actor: { nickname: '同学' },
    relatedType: 'TASK', relatedId: 9, subjectTitle: '取件任务' })
  assert.equal(task.body, '取件任务')
  assert.equal(task.action, '退回了你的提交，请修改后补交')
  assert.equal(task.link, '查看任务')
})

test('私信相隔五分钟或跨北京时间零点时分段，今天不显示日期', () => {
  const now = Date.parse('2026-12-25T22:20Z')
  const at = '2026-12-26T06:00:00'
  assert.equal(divider(at, '2026-12-26T05:55:01', now), '')
  assert.equal(divider(at, '2026-12-26T05:55:00', now), '06:00')
  assert.equal(divider('2026-12-25T00:01:00', '2026-12-24T23:59:00', now), '昨天 00:01')
  assert.equal(divider('2026-12-24T20:30:00', undefined, now), '星期四 20:30')
  assert.equal(divider('2026-12-19T20:30:00', undefined, now), '12月19日 20:30')
  assert.equal(divider('2025-01-02T03:04:00', undefined, now), '2025年1月2日 03:04')
})
