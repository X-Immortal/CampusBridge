import { uuid } from './uuid'
import * as sample from './fixtures'
import assert from 'node:assert/strict'
import test from 'node:test'
import type { PostsApi, ReplyView } from '../../entry/src/main/ets/business/api'
import { ServiceError } from '../../entry/src/main/ets/business/session'
import { editable, postError, submission, topicText, topicError } from '../../entry/src/main/ets/community/posts'
import { children, collapsed, discussion, likeComment, rows, RowKind } from '../../entry/src/main/ets/community/discussion'

test('发帖校验与作者编辑范围', () => {
  assert.equal(topicText('  ## 仙林  '), '仙林')
  assert.ok(topicError(['1', '2', '3', '4', '5'], '6'))
  assert.equal(topicError(['1', '2', '3', '4', '5'], '#5'), '')
  assert.ok(topicError([], '课'.repeat(21)))
  assert.equal(topicError([], '📚'.repeat(20)), '')
  assert.ok(topicError([], '📚'.repeat(21)))
  assert.equal(postError('  ', '正文')?.field, 'title')
  assert.equal(postError('标题', '  ')?.field, 'body')
  assert.equal(postError('标题', '正文'), undefined)
  assert.equal(postError('字'.repeat(101), '正文')?.field, 'title')
  assert.equal(postError('标题', '字'.repeat(5001))?.field, 'body')
  assert.ok(editable({ ...sample.post, authorId: uuid(1), status: 'REJECTED', tags: [] }, uuid(1)))
  assert.ok(!editable({ ...sample.post, authorId: uuid(1), status: 'PENDING_REVIEW', tags: [] }, uuid(1)))
  assert.ok(!editable({ ...sample.post, authorId: uuid(1), status: 'CLOSED', tags: [] }, uuid(2)))
})

test('编辑配图按原图顺序提交保留列表，分开处理未改动、移除全部和追加新图', () => {
  const original = [{ ...sample.file, id: uuid(1), fileUrl: 'a' }, { ...sample.file, id: uuid(2), fileUrl: 'b' }]
  const prepare = (...images: string[]) => submission(' 标题', '正文 ', ['校园'], original, images)
  assert.equal(prepare('a', 'b').data.keepFileIds, undefined)
  assert.equal(prepare('a', 'b', 'new').data.keepFileIds, undefined)
  assert.deepEqual(prepare('b', 'a', 'new2', 'new1'), {
    data: { title: '标题', content: '正文', tags: ['校园'], keepFileIds: [uuid(2), uuid(1)] }, uploads: ['new2', 'new1']
  })
  assert.deepEqual(prepare('new').data.keepFileIds, [])
  assert.deepEqual(prepare('a').data.keepFileIds, [uuid(1)])
})

function response<T>(data: T) {
  return { data: { data } }
}

test('从互动通知跨两级分页定位，补齐异页置顶楼的预览，再向前加载并去重', async () => {
  const api = {
    locateReply: async () => response({ rootId: uuid(22), rootOffset: 21, childOffset: 43 }),
    listReplies: async (post: string, page: number, size: number) => {
      assert.deepEqual([post, page, size], [uuid(1), 2, 20])
      return response({ total: 25, items: [{ id: uuid(22), childCount: 45, childPreview: [{ id: uuid(80) }, { id: uuid(81) }] }] })
    },
    listChildren: async (post: string, root: string, page: number, size: number) => {
      if (root === uuid(11) && size === 2) return response({ total: 3, items: [{ id: uuid(31) }, { id: uuid(32) }] })
      assert.equal(root, uuid(22))
      return response({ total: 45, items: page === 3 ? [{ id: uuid(123) }] : [{ id: uuid(111) }, { id: uuid(123) }] })
    }
  } as unknown as PostsApi
  const page = await discussion(api, uuid(1), { ...sample.reply, id: uuid(11) }, 1, uuid(123))
  assert.equal(page.target?.id, uuid(123))
  assert.equal(page.missing, false)
  assert.equal(page.threads[0].root.id, uuid(11))
  assert.equal(page.threads[0].children.length, 2)
  assert.ok(rows(page.threads).some(row => row.kind === RowKind.Earlier))
  const thread = await children(api, uuid(1), page.threads[1], 2)
  assert.deepEqual(thread.children.map(c => c.id), [uuid(111), uuid(123)])
  assert.equal(thread.first, 2)
  assert.equal(thread.last, 3)
})

test('失效目标仍保留原帖讨论，当前页已含置顶楼时不重复插入，网络失败允许重试', async () => {
  const error = (status: number) => ({
    locateReply: async () => { throw new ServiceError(status, 'TEST', '测试') },
    listReplies: async () => response({ total: 2, items: [{ id: uuid(1) }, { id: uuid(2) }] })
  } as unknown as PostsApi)
  const result = await discussion(error(404), uuid(1), { ...sample.reply, id: uuid(2) }, 1, uuid(3))
  assert.equal(result.missing, true)
  assert.deepEqual(result.threads.map(row => row.root.id), [uuid(2), uuid(1)])
  await assert.rejects(discussion(error(503), uuid(1), undefined, 1, uuid(3)), ServiceError)
})

test('收起楼层时仅保留两条预览，点赞结果同步至预览', () => {
  const reply: ReplyView = { ...sample.reply, id: uuid(2), rootReplyId: uuid(1), likeCount: 3 }
  const root = collapsed({ ...sample.reply, id: uuid(1), childCount: 4, childPreview: [reply, { ...sample.reply, id: uuid(3) }, { ...sample.reply, id: uuid(4) }] })
  const liked = likeComment([root], reply)
  assert.equal(liked[0].children[0].likeCount, 4)
  assert.equal(collapsed(liked[0].root).children[0].likedByCurrentUser, true)
  assert.equal(rows(liked).at(-1)?.remaining, 2)
})
