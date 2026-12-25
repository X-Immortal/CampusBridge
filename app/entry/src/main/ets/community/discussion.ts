import type { PostsApi, ReplyLocation, ReplyView } from '../business/api'
import { ServiceError } from '../business/session'

const pageSize = 20
const previewSize = 2

export interface Thread {
  root: ReplyView
  children: ReplyView[]
  first: number
  last: number
  total: number
}

export interface Discussion {
  threads: Thread[]
  page: number
  pages: number
  missing: boolean
  target?: ReplyView
}

export enum RowKind { Comment, Earlier, More }

export interface DiscussionRow {
  kind: RowKind
  thread: Thread
  reply?: ReplyView
  remaining?: number
}

export function collapsed(root: ReplyView): Thread {
  const children = root.childPreview?.slice(0, previewSize) ?? []
  return { root, children, first: 1, last: 0, total: root.childCount ?? children.length }
}

export function rows(threads: Thread[]): DiscussionRow[] {
  const result: DiscussionRow[] = []
  for (const thread of threads) {
    result.push({ kind: RowKind.Comment, thread, reply: thread.root })
    if (thread.first > 1) result.push({ kind: RowKind.Earlier, thread })
    for (const reply of thread.children) result.push({ kind: RowKind.Comment, thread, reply })
    const remaining = Math.max(0, thread.total - (thread.last ? thread.last * pageSize : thread.children.length))
    if (remaining || thread.last) result.push({ kind: RowKind.More, thread, remaining })
  }
  return result
}

export async function children(api: PostsApi, postId: number, thread: Thread, page: number): Promise<Thread> {
  const result = (await api.listChildren(postId, thread.root.id!, page, pageSize)).data.data
  const old = thread.last ? thread.children : []
  const ids = new Set(old.map(reply => reply.id))
  const fresh = result?.items?.filter(reply => !ids.has(reply.id)) ?? []
  const children = page < thread.first ? fresh.concat(old) : old.concat(fresh)
  const total = result?.total ?? children.length
  const root = page === 1 ? { ...thread.root, childCount: total, childPreview: children.slice(0, previewSize) } : thread.root
  return { root, children, total, first: thread.last ? Math.min(thread.first, page) : page, last: Math.max(thread.last, page) }
}

async function visible<T>(read: () => Promise<T>): Promise<T | undefined> {
  try {
    return await read()
  } catch (error) {
    if (error instanceof ServiceError && error.status === 404) return undefined
    throw error
  }
}

// 定位接口返回从零开始的偏移。一级评论和楼内回复各自分页，置顶只影响显示顺序。
export async function discussion(api: PostsApi, postId: number, pin?: ReplyView, page = 1, targetId?: number): Promise<Discussion> {
  let location: ReplyLocation | undefined
  if (targetId) {
    location = await visible(async () => (await api.locateReply(postId, targetId)).data.data)
    page = Math.floor((location?.rootOffset ?? 0) / pageSize) + 1
  }
  const data = (await api.listReplies(postId, page, pageSize)).data.data
  const roots = data?.items?.slice() ?? []
  const pages = Math.max(1, Math.ceil((data?.total ?? 0) / pageSize))
  if (page > pages && !roots.length) {
    const last = await discussion(api, postId, pin, pages)
    return { ...last, missing: !!targetId }
  }
  if (pin?.id) {
    const index = roots.findIndex(row => row.id === pin.id)
    if (index >= 0) roots.unshift(...roots.splice(index, 1))
    else if (pages > 1) {
      const extra = await visible(async () => (await api.listChildren(postId, pin.id!, 1, previewSize)).data.data)
      if (extra) roots.unshift({ ...pin, childCount: extra.total, childPreview: extra.items })
    }
  }
  const threads = roots.map(collapsed)
  const index = threads.findIndex(item => item.root.id === location?.rootId)
  let target: ReplyView | undefined
  if (index >= 0 && targetId) {
    const thread = threads[index]
    if (location?.childOffset != null && location.childOffset >= thread.children.length) {
      const childPage = Math.floor(location.childOffset / pageSize) + 1
      threads[index] = await visible(() => children(api, postId, thread, childPage)) ?? thread
    }
    target = thread.root.id === targetId ? thread.root : threads[index].children.find(row => row.id === targetId)
  }
  return { threads, page, pages, target, missing: !!targetId && !target }
}

export function likeComment(threads: Thread[], reply: ReplyView): Thread[] {
  const liked = !reply.likedByCurrentUser
  const changed = { ...reply, likedByCurrentUser: liked, likeCount: Math.max(0, (reply.likeCount ?? 0) + (liked ? 1 : -1)) }
  const replace = (row: ReplyView) => row.id === reply.id ? changed : row
  return threads.map(thread => {
    if (thread.root.id === reply.id) return { ...thread, root: changed }
    if (thread.root.id !== reply.rootReplyId) return thread
    const root = { ...thread.root, childPreview: thread.root.childPreview?.map(replace) }
    return { ...thread, root, children: thread.children.map(replace) }
  })
}
