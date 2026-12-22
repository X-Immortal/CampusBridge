import { onMounted, watch, type Ref } from 'vue'
import type { Schema } from '@/api/types'
import { usePageBounds } from './useQueryPage'
import { useRequest } from './useRequest'
import { taskRoles } from '@/constants/task'

export type ProfileItem = Omit<Schema<'ContentItemView'>, 'itemType' | 'status'> & (
  | { itemType: 'POST'; status: Schema<'PostView'>['status'] }
  | { itemType: 'TASK'; status: Schema<'PublicTaskSummary'>['status'] }
)

export function profileTask({ id, ...task }: Schema<'PublicTaskSummary'>): ProfileItem {
  return {
    ...task,
    itemType: 'TASK',
    sourceId: id,
    tags: [],
    deadline: task.status === 'OPEN' ? task.deadline : undefined
  }
}

export function profilePost(post: Schema<'PostView'>): ProfileItem {
  return {
    itemType: 'POST',
    sourceId: post.id,
    status: post.status,
    title: post.title,
    summary: post.content,
    tags: post.tags ?? [],
    authorId: post.authorId,
    authorName: post.authorName,
    authorAvatarUrl: post.authorAvatarUrl,
    createdAt: post.createdAt,
    viewerLiked: post.viewerLiked,
    viewerMarked: post.viewerMarked,
    likeCount: post.likeCount,
    markCount: post.markCount,
    replyCount: post.replyCount,
    imageCount: post.imageCount,
    images: post.coverUrl ? [post.coverUrl] : []
  }
}

export type ProfileReviewSummary = ReturnType<typeof profileReviewSummary>

export function profileReviewSummary(summary: Schema<'ReviewSummary'>) {
  const roles = (['requester', 'provider'] as const).map(role => {
    const count = summary[`${role}ReviewCount`] ?? 0
    const rate = summary[`${role}PositiveRate`]
    return {
      role: role === 'requester' ? taskRoles.REQUESTER : taskRoles.PROVIDER,
      completed: summary[`${role}CompletedCount`] ?? 0,
      reviews: count,
      positiveRate: count && rate != null ? Math.round(rate * 100) + '%' : undefined,
      breaches: summary[`${role}BreachCount`] ?? 0
    }
  })
  const reviewCount = roles.reduce((sum, role) => sum + role.reviews, 0)
  return {
    averageRating: reviewCount && summary.averageRating ? summary.averageRating.toFixed(1) : undefined,
    reviewCount,
    roles
  }
}

export function useProfilePage<T extends { total?: number; size?: number }>(
  userId: () => number,
  page: Ref<number>,
  fetchPage: (id: number, query: { page: number; size: number }) => Promise<T>
) {
  const { data, loading, error, load } = useRequest<T>()
  const size = 10
  const reload = () => load(() => fetchPage(userId(), { page: page.value, size }))
  usePageBounds(page, data, size)
  watch([userId, page], reload, { immediate: true })
  useProfileScroll(loading)
  return { data, loading, error, reload }
}

// 路由返回时主页的资料和列表分两次加载，等列表渲染后再应用历史位置。
export function useProfileScroll(loading: Ref<boolean>) {
  const top = window.history.state?.scroll?.top
  if (!top) return
  const restore = () => window.scrollTo(0, top)
  onMounted(() => {
    if (loading.value) watch(loading, restore, { once: true, flush: 'post' })
    else restore()
  })
}
