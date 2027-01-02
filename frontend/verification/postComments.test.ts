import { uuid } from './uuid'
import assert from 'node:assert/strict'
import { it } from 'node:test'
import { reply } from './fixtures'
import { commentThreads, mergeReplies, previewReplies } from '@/composables/postComments'

it('置顶评论只出现一次，保留列表里的回复预览、点赞状态和其他评论的顺序', () => {
  const pinned = reply(2)
  const rows = [reply(1), reply(2, { childCount: 1, childPreview: [reply(4)], likedByCurrentUser: true }), reply(3)]
  assert.deepEqual(commentThreads(rows, pinned.id, pinned), [rows[1], rows[0], rows[2]])
  assert.deepEqual(commentThreads(rows), rows)
  assert.deepEqual(commentThreads([rows[0]], pinned.id, rows[1]), [rows[1], rows[0]])
  assert.deepEqual(commentThreads([rows[0]], uuid(3), pinned), [rows[0]])
})

it('收起时只显示前两条回复，展开和向前翻页时保留已显示的回复', () => {
  const root = reply(7, { childPreview: [reply(1), reply(2), reply(3)] })
  assert.deepEqual(previewReplies(root), [reply(1), reply(2)])
  const current = [reply(2, { likedByCurrentUser: true }), reply(3)]
  assert.deepEqual(mergeReplies(current, [reply(1), reply(2)], true), [reply(1), ...current])
  assert.deepEqual(mergeReplies(current, [reply(3), reply(4)], false), [...current, reply(4)])
})
