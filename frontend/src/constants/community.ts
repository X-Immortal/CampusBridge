import type { Query, Schema } from '@/api/types'

export const suggestedPostTags = ['求助', '校园生活', '学习', '找搭子', '闲置', '活动'] as const
export const maxPostTags = 5
export const maxPostTagLength = 20
export const postStatuses = {
  PUBLISHED: '已发布', PENDING_REVIEW: '待审核', HIDDEN: '已隐藏', CLOSED: '已锁定',
  DELETED: '已删除', REJECTED: '审核驳回'
} satisfies Record<NonNullable<Schema<'PostView'>['status']>, string>
export const replyStatuses = {
  PUBLISHED: '已发布', HIDDEN: '已隐藏', DELETED: '已删除'
} satisfies Record<NonNullable<Schema<'ReplyView'>['status']>, string>
export const postInteractions = {
  LIKE: '点赞', MARK: '收藏'
} satisfies Record<Schema<'CreatePostInteractionRequest'>['type'], string>
export const contentSorts = {
  CREATED_AT: '最新发布', DEADLINE: '截止时间'
} satisfies Record<NonNullable<Query<'listContent'>['sortBy']>, string>
