import assert from 'node:assert/strict'
import { it } from 'node:test'
import { commentThreads, mergeReplies, previewReplies } from '@/composables/postComments'

it('置顶评论只出现一次，保留列表里的回复预览、点赞状态和其他评论的顺序', () => {
  const pinned = { id: 2, childCount: 0, childPreview: [] }
  const rows = [{ id: 1 }, { id: 2, childCount: 1, childPreview: [{ id: 4 }], likedByCurrentUser: true }, { id: 3 }]
  assert.deepEqual(commentThreads(rows, pinned.id, pinned), [rows[1], rows[0], rows[2]])
  assert.deepEqual(commentThreads(rows), [{ id: 1 }, rows[1], { id: 3 }])
  assert.deepEqual(commentThreads([rows[0]], pinned.id, rows[1]), [rows[1], rows[0]])
  assert.deepEqual(commentThreads([rows[0]], 3, pinned), [rows[0]])
})

it('收起时只显示前两条回复，展开和向前翻页时保留已显示的回复', () => {
  const root = { childPreview: [{ id: 1 }, { id: 2 }, { id: 3 }] }
  assert.deepEqual(previewReplies(root), [{ id: 1 }, { id: 2 }])
  const current = [{ id: 2, likedByCurrentUser: true }, { id: 3 }]
  assert.deepEqual(mergeReplies(current, [{ id: 1 }, { id: 2 }], true), [{ id: 1 }, ...current])
  assert.deepEqual(mergeReplies(current, [{ id: 3 }, { id: 4 }], false), [...current, { id: 4 }])
})
