import type { Query, Schema } from '@/api/types'

export const postCategories = {
  INQUIRY_HELP: '求助问答', SECOND_HAND: '二手交易', TEAM_FRIEND: '组队交友', CAMPUS_SOCIAL: '校园交流'
} satisfies Record<Schema<'CreatePostRequest'>['category'], string>
export const postStatuses = {
  PUBLISHED: '已发布', PENDING_REVIEW: '待审核', HIDDEN: '已隐藏', CLOSED: '已关闭',
  DELETED: '已删除', REJECTED: '审核驳回'
} satisfies Record<NonNullable<Schema<'PostView'>['status']>, string>
export const replyStatuses = {
  PUBLISHED: '已发布', HIDDEN: '已隐藏', DELETED: '已删除'
} satisfies Record<NonNullable<Schema<'ReplyView'>['status']>, string>
export const postInteractions = {
  LIKE: '点赞', MARK: '收藏'
} satisfies Record<Schema<'CreatePostInteractionRequest'>['type'], string>
export const contentTypes = {
  TASK: '任务', POST: '帖子'
} satisfies Record<NonNullable<Schema<'ContentItemView'>['itemType']>, string>
export const contentSorts = {
  CREATED_AT: '最新发布', DEADLINE: '截止时间'
} satisfies Record<NonNullable<Query<'listContent'>['sortBy']>, string>
