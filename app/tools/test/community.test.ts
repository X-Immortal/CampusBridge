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
  assert.ok(editable({ ...sample.post, authorId: 1, status: 'REJECTED', tags: [] }, 1))
  assert.ok(!editable({ ...sample.post, authorId: 1, status: 'PENDING_REVIEW', tags: [] }, 1))
  assert.ok(!editable({ ...sample.post, authorId: 1, status: 'CLOSED', tags: [] }, 2))
})

test('编辑配图按原图顺序提交保留列表，分开处理未改动、移除全部和追加新图', () => {
  const original = [{ ...sample.file, id: 1, fileUrl: 'a' }, { ...sample.file, id: 2, fileUrl: 'b' }]
  const prepare = (...images: string[]) => submission(' 标题', '正文 ', ['校园'], original, images)
  assert.equal(prepare('a', 'b').data.keepFileIds, undefined)
  assert.equal(prepare('a', 'b', 'new').data.keepFileIds, undefined)
  assert.deepEqual(prepare('b', 'a', 'new2', 'new1'), {
    data: { title: '标题', content: '正文', tags: ['校园'], keepFileIds: [2, 1] }, uploads: ['new2', 'new1']
  })
  assert.deepEqual(prepare('new').data.keepFileIds, [])
  assert.deepEqual(prepare('a').data.keepFileIds, [1])
})

function response<T>(data: T) {
  return { data: { data } }
}

test('从互动通知跨两级分页定位，补齐异页置顶楼的预览，再向前加载并去重', async () => {
  const api = {
    locateReply: async () => response({ rootId: 22, rootOffset: 21, childOffset: 43 }),
    listReplies: async (post: number, page: number, size: number) => {
      assert.deepEqual([post, page, size], [1, 2, 20])
      return response({ total: 25, items: [{ id: 22, childCount: 45, childPreview: [{ id: 80 }, { id: 81 }] }] })
    },
    listChildren: async (post: number, root: number, page: number, size: number) => {
      if (root === 11 && size === 2) return response({ total: 3, items: [{ id: 31 }, { id: 32 }] })
      assert.equal(root, 22)
      return response({ total: 45, items: page === 3 ? [{ id: 123 }] : [{ id: 111 }, { id: 123 }] })
    }
  } as unknown as PostsApi
  const page = await discussion(api, 1, { ...sample.reply, id: 11 }, 1, 123)
  assert.equal(page.target?.id, 123)
  assert.equal(page.missing, false)
  assert.equal(page.threads[0].root.id, 11)
  assert.equal(page.threads[0].children.length, 2)
  assert.ok(rows(page.threads).some(row => row.kind === RowKind.Earlier))
  const thread = await children(api, 1, page.threads[1], 2)
  assert.deepEqual(thread.children.map(c => c.id), [111, 123])
  assert.equal(thread.first, 2)
  assert.equal(thread.last, 3)
})

test('失效目标仍保留原帖讨论，当前页已含置顶楼时不重复插入，网络失败允许重试', async () => {
  const error = (status: number) => ({
    locateReply: async () => { throw new ServiceError(status, 'TEST', '测试') },
    listReplies: async () => response({ total: 2, items: [{ id: 1 }, { id: 2 }] })
  } as unknown as PostsApi)
  const result = await discussion(error(404), 1, { ...sample.reply, id: 2 }, 1, 3)
  assert.equal(result.missing, true)
  assert.deepEqual(result.threads.map(row => row.root.id), [2, 1])
  await assert.rejects(discussion(error(503), 1, undefined, 1, 3), ServiceError)
})

test('收起楼层时仅保留两条预览，点赞结果同步至预览', () => {
  const reply: ReplyView = { ...sample.reply, id: 2, rootReplyId: 1, likeCount: 3 }
  const root = collapsed({ ...sample.reply, id: 1, childCount: 4, childPreview: [reply, { ...sample.reply, id: 3 }, { ...sample.reply, id: 4 }] })
  const liked = likeComment([root], reply)
  assert.equal(liked[0].children[0].likeCount, 4)
  assert.equal(collapsed(liked[0].root).children[0].likedByCurrentUser, true)
  assert.equal(rows(liked).at(-1)?.remaining, 2)
})
