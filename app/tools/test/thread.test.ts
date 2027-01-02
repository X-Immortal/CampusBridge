import { uuid } from './uuid'
import * as sample from './fixtures'
import assert from 'node:assert/strict'
import test from 'node:test'
import type { ChatApi, MessageContext, MessageView, SendMessageRequest } from '../../entry/src/main/ets/business/api'
import { deliver, ThreadHistory } from '../../entry/src/main/ets/messages/thread'

function page(sequences: number[], hasMore = false) {
  return { data: { data: { items: sequences.map(sequence => ({ id: uuid(100 - sequence), sequence, conversationId: uuid(7) })), hasMore } } }
}

test('分页补消息以服务端游标为准，推送更晚的消息和加载历史都不会造成中间缺页', async () => {
  const seen: number[] = []
  const prepended: number[] = []
  const api = {
    async listMessages(id: string, before?: number, after?: number) {
      assert.equal(id, uuid(7))
      if (before) {
        assert.equal(before, 3)
        return page([1, 2])
      }
      if (after === undefined) return page([3, 4], true)
      seen.push(after)
      if (after === 4) return page([5, 6], true)
      if (after === 6) return page([7, 8])
      return page([])
    }
  } as unknown as ChatApi
  const history = new ThreadHistory(uuid(7), api, () => true, (_, count) => prepended.push(count))
  await history.history()
  assert.ok(history.hasOlder)
  history.merge([{ ...sample.message, id: uuid(92), sequence: 8, conversationId: uuid(7) }])
  await history.catchUp()
  await history.history()
  assert.equal(prepended.at(-1), 2)
  assert.equal(history.hasOlder, false)
  await history.catchUp()
  assert.deepEqual(seen, [4, 6, 8])
  assert.deepEqual(history.messages.map(m => m.sequence), [1, 2, 3, 4, 5, 6, 7, 8])
})

test('会话被详情页遮挡时停止已读请求，返回后从空会话补拉，合并并发到达的通知', async () => {
  let visible = true
  const seen: number[] = []
  const api = {
    async listMessages(_id: string, _before?: number, after?: number) {
      if (after === undefined) return page([])
      seen.push(after)
      return page([after + 1])
    }
  } as unknown as ChatApi
  const history = new ThreadHistory(uuid(7), api, () => visible, () => {})
  await history.history()
  visible = false
  await history.catchUp()
  await history.history()
  assert.deepEqual(seen, [])
  visible = true
  await Promise.all([history.catchUp(), history.catchUp(), history.catchUp()])
  assert.deepEqual(seen, [0, 1])
})

test('图片和文字分别发送，只给第一条附来源，文字失败后只重试文字', async () => {
  const context: MessageContext = { type: 'POST', id: uuid(42) }
  const file = { filename: 'sample.png', type: 'image/png', bytes: new ArrayBuffer(4) }
  const sent: MessageView[] = []
  const images: MessageContext[] = []
  let texts = 0
  const api = {
    async sendImageMessage(_id: string, _file: object, quote: MessageContext) {
      images.push(quote)
      return { data: { data: { id: uuid(1), type: 'IMAGE' } } }
    },
    async sendMessage(_id: string, body: SendMessageRequest) {
      assert.equal(body.context, undefined)
      assert.equal(body.content, '我想参加')
      if (++texts === 1) throw new Error('网络异常')
      return { data: { data: { id: uuid(2), type: 'TEXT' } } }
    }
  } as unknown as ChatApi
  const record = (m: MessageView) => { sent.push(m); return true }
  await assert.rejects(deliver(api, uuid(7), ' 我想参加 ', file, context, record), /网络异常/)
  assert.deepEqual(sent.map(m => m.id), [uuid(1)])
  await deliver(api, uuid(7), '我想参加', undefined, undefined, record)
  assert.deepEqual(sent.map(m => m.id), [uuid(1), uuid(2)])
  assert.deepEqual(images, [context])
})
