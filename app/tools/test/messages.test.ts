import { uuid } from './uuid'
import * as sample from './fixtures'
import { NoticeStream, mergeMessages, missingTitles, parseFrame } from '../../entry/src/main/ets/messages/chat'
import assert from 'node:assert/strict'
import test from 'node:test'
import { addVisitMarks, divider, highlighted, needsRead, noticeLine, preferredChannel } from '../../entry/src/main/ets/messages/presentation'

test('进入通知后保留未查看圆点，服务端已读和本次查看相互独立', () => {
  const marks = new Map<string, boolean>()
  const old = { ...sample.notification, id: uuid(1), readAt: '2026-12-27' }
  const opened = { ...sample.notification, id: uuid(2) }
  const recent = { ...sample.notification, id: uuid(3) }
  marks.set(uuid(2), false)
  addVisitMarks(marks, [uuid(1), uuid(2)])
  assert.equal(highlighted(old, marks), true)
  assert.equal(needsRead(old, marks), false)
  assert.equal(highlighted(opened, marks), false)
  assert.equal(needsRead(opened, marks), false)
  assert.equal(highlighted(recent, marks), true)
  assert.equal(needsRead(recent, marks), true)
  assert.equal(highlighted(old, new Map()), false)
})

test('通知区分直接评论、楼内回复和失效目标，按角色展示验收信息', () => {
  const comment = noticeLine({ ...sample.notification, type: 'POST_REPLY', actor: { ...sample.notificationActor, nickname: '同学' }, relatedType: 'POST', relatedId: uuid(1),
    reply: { ...sample.notificationReply, id: uuid(2), content: '我也需要', parentId: uuid(1), parentContent: '一起去吗', canReply: true } })
  assert.equal(comment.action, '回复了你的评论')
  assert.equal(comment.body, '我也需要')
  assert.equal(comment.link, '回复')
  assert.equal(comment.source, '我：一起去吗')
  assert.equal(noticeLine({ ...comment.notice, targetUnavailable: true }).link, '')
  assert.equal(noticeLine({ ...sample.notification, type: 'ACCOUNT_ENABLED', relatedType: 'USER', relatedId: uuid(7) }).link, '')
  const task = noticeLine({ ...sample.notification, type: 'COMPLETION_REJECTED', actor: { ...sample.notificationActor, nickname: '同学' },
    relatedType: 'TASK', relatedId: uuid(9), subjectTitle: '取件任务' })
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

test('私信归并只接收当前会话内的消息，重连补拉时去重并按序号排序', () => {
  const first = { ...sample.message, id: uuid(9), sequence: 1, conversationId: uuid(5) }
  const second = { ...sample.message, id: uuid(8), sequence: 2, conversationId: uuid(5) }
  const third = { ...sample.message, id: uuid(7), sequence: 3, conversationId: uuid(5) }
  assert.deepEqual(mergeMessages([first, third], [second, third, { ...sample.message, id: uuid(6), sequence: 4, conversationId: uuid(7) }], uuid(5)), [first, second, third])
  assert.equal(parseFrame('invalid'), undefined)
  assert.equal(parseFrame(JSON.stringify({ type: 'MESSAGE', conversationId: uuid(4), message: first })), undefined)
  assert.equal(parseFrame(JSON.stringify({ type: 'MESSAGE', conversationId: uuid(5), message: first }))?.message?.id, first.id)
  assert.equal(parseFrame(JSON.stringify({ type: 'TYPING', conversationId: uuid(5), typing: false }))?.typing, false)
})

test('已读回执只接受有效会话和正整数序号', () => {
  const read = { type: 'READ', conversationId: uuid(5), actorId: uuid(2), sequence: 3 }
  assert.deepEqual(parseFrame(JSON.stringify(read)), read)
  assert.equal(parseFrame(JSON.stringify({ ...read, conversationId: 5 })), undefined)
  for (const sequence of [0, 1.5, '3', uuid(1), undefined]) {
    assert.equal(parseFrame(JSON.stringify({ ...read, sequence })), undefined)
  }
})

test('通知流允许跨分片的事件和心跳，收到变化后重新读取当前用户可见内容', () => {
  const events: string[] = []
  const stream = new NoticeStream(() => events.push('ready'), () => events.push('change'))
  stream.feed('event: connected\ndata: ok\n\n: heartbeat\n\nevent: noti')
  stream.feed('fication.created\ndata: {"id":3}\n\nevent: notification.read-all\ndata: {}\n\n')
  assert.deepEqual(events, ['ready', 'change', 'change'])
})

test('批量查询引用标题区分任务和同编号帖子，已查和正在查的内容不重复请求', () => {
  const messages = [{ ...sample.message, contextType: 'POST' as const, contextId: uuid(7) }, { ...sample.message, contextType: 'TASK' as const, contextId: uuid(9) }]
  const links = missingTitles(messages.concat(messages), { type: 'TASK', id: uuid(7) }, new Map(), new Set(['TASK:' + uuid(9)]))
  assert.deepEqual(links, [{ type: 'TASK', id: uuid(7) }, { type: 'POST', id: uuid(7) }])
  assert.deepEqual(missingTitles(messages, undefined, new Map([['POST:' + uuid(7), '']]), new Set(['TASK:' + uuid(9)])), [])
})

test('进入消息时仅通知有未读才默认打开通知，其余情况先看私信', () => {
  assert.equal(preferredChannel(0, 1), 1)
  assert.equal(preferredChannel(0, 0), 0)
  assert.equal(preferredChannel(3, 4), 0)
  assert.equal(preferredChannel(4, 0), 0)
})
