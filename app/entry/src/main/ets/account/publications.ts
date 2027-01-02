import type { FeedItem } from '../business/format'
import { postFilters } from '../community/posts'
import type {
  MyReplyPostView, PostView, PublicReviewView, PublicTaskSummary, ReviewSummary
} from '../business/api'
import type { Services } from '../business/session'

export enum ProfileTab { Posts, Tasks, Reviews, Comments, Bookmarks }

export interface Publication {
  id: string
  card?: FeedItem
  status?: string
  comments?: MyReplyPostView
  review?: PublicReviewView
}

export function profilePost(post: PostView, marked = false): Publication {
  return {
    id: post.id ?? '', status: post.status,
    card: {
      itemType: 'POST', sourceId: post.id, title: post.title, summary: post.content, createdAt: post.createdAt,
      authorName: post.authorName, authorId: post.authorId, authorAvatarUrl: post.authorAvatarUrl,
      images: post.coverUrl ? [post.coverUrl] : [], imageCount: post.imageCount, tags: post.tags,
      viewerLiked: post.viewerLiked ?? false, viewerMarked: post.viewerMarked ?? marked, likeCount: post.likeCount,
      markCount: post.markCount, replyCount: post.replyCount
    }
  }
}

export function profileTask(item: PublicTaskSummary): Publication {
  const { id, status, ...data } = item
  return {
    id: id ?? '', status,
    card: { ...data, tags: [], itemType: 'TASK', sourceId: id, deadline: status === 'OPEN' ? item.deadline : undefined }
  }
}

export interface PageData {
  items?: Publication[]
  total?: number
}

export async function publications(api: Services, id: string, self: boolean, tab: ProfileTab, page: number,
  query = '', topic = '', filter = 0, size = 12): Promise<PageData> {
  const tag = topic || undefined
  const keyword = query.trim() || undefined
  if (tab === ProfileTab.Tasks) {
    const value = (await api.profile.publicTasks(id, page, size)).data.data
    return { items: value?.items?.map(profileTask), total: value?.total }
  }
  if (tab === ProfileTab.Reviews) {
    const value = (await api.publicReviews.list(id, page, size)).data.data
    return { items: value?.items?.map(review => ({ id: review.id ?? '', review })), total: value?.total }
  }
  if (self && tab === ProfileTab.Comments) {
    const value = (await api.posts.listMyRepliedPosts(keyword, tag, undefined, page, size)).data.data
    return { items: value?.items?.map(comments => ({ id: comments.post?.id ?? '', comments })), total: value?.total }
  }
  if (self && tab === ProfileTab.Bookmarks) {
    const value = (await api.posts.getMarkedPosts(tag)).data.data ?? []
    const key = keyword?.toLocaleLowerCase()
    const items = value.filter(item => !key ||
      [item.title, item.content].some(text => text?.toLocaleLowerCase().includes(key)))
    return { items: items.map(item => profilePost(item, true)), total: items.length }
  }
  const value = self ? (await api.posts.listMyPosts(keyword, tag, postFilters[filter - 1], page, size)).data.data
    : (await api.profile.publicPosts(id, undefined, undefined, undefined, page, size)).data.data
  return { items: value?.items?.map(item => profilePost(item)), total: value?.total }
}

export interface Reputation {
  role: string
  completed: number
  reviews: number
  rate: string
  breaches: number
}

export function reputation(summary: Partial<ReviewSummary> = {}): Reputation[] {
  return (['requester', 'provider'] as const).map(role => {
    const reviews = summary[`${role}ReviewCount`] ?? 0
    const rate = summary[`${role}PositiveRate`]
    return {
      role: role === 'requester' ? '发布人' : '接单人', reviews,
      completed: summary[`${role}CompletedCount`] ?? 0, breaches: summary[`${role}BreachCount`] ?? 0,
      rate: reviews && rate != null ? Math.round(rate * 100) + '%' : ''
    }
  })
}
