import type { Query, Schema } from '@/api/types'

export const maxPostImages = 9
export const maxPostTags = 5
export const maxPostTagLength = 20
export const postStatuses = {
  PUBLISHED: '已发布', PENDING_REVIEW: '待审核', HIDDEN: '已隐藏', CLOSED: '已关闭评论',
  DELETED: '已删除', REJECTED: '审核驳回'
} satisfies Record<NonNullable<Schema<'PostView'>['status']>, string>
export const replyStatuses = {
  PUBLISHED: '已发布', HIDDEN: '已隐藏', DELETED: '已删除'
} satisfies Record<NonNullable<Schema<'ReplyView'>['status']>, string>
export const postInteractions = {
  LIKE: '点赞', MARK: '收藏'
} satisfies Record<Schema<'CreatePostInteractionRequest'>['type'], string>
export const contentSorts = {
  DEADLINE: '最早截止', CREATED_AT: '最新发布'
} satisfies Record<NonNullable<Query<'listContent'>['sortBy']>, string>
