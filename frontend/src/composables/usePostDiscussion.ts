import { isUuid } from '@/api/uuid'
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { listReplies, listReplyChildren, locateReply } from '@/api/community'
import { ApiError } from '@/api/http'
import type { Schema } from '@/api/types'
import { useSessionStore } from '@/stores/session'
import { commentThreads, mergeReplies, previewReplies, previewSize } from './postComments'
import { useRequest } from './useRequest'
import { refreshOnChange } from './tabChanges'

type Reply = Schema<'ReplyView'>
interface ExpandedChildrenState {
  items: Reply[]
  firstPage: number
  page: number
  total: number
  loading: boolean
  error: boolean
}

export function usePostDiscussion(
  props: { post: Schema<'PostView'>; pinnedReply?: Reply },
  paused: () => boolean,
  locate: (id?: string) => void
) {
  const session = useSessionStore()
  const route = useRoute()
  const pageSize = 20
  const page = ref(1)
  const expanded = reactive<Record<string, ExpandedChildrenState>>({})
  const activeId = ref<string>()
  const { data, loading, error, load } = useRequest<Awaited<ReturnType<typeof readPage>>>()
  const threads = computed(() => commentThreads(data.value?.items ?? [], props.pinnedReply?.id, data.value?.extra))
  const focusedId = ref<string>()
  const missingReply = ref(false)
  const focusError = ref(false)

  async function readPage(current: number) {
    const postId = props.post.id!
    const result = await listReplies(postId, { page: current, size: pageSize })
    const pin = props.pinnedReply
    let extra: Reply | undefined
    // 详情只带置顶评论本身。它在其他分页时，单独补齐楼内预览。
    if (pin?.id && (result.total ?? 0) > pageSize && !result.items?.some(row => row.id === pin.id)) {
      try {
        const children = await listReplyChildren(postId, pin.id, { page: 1, size: previewSize })
        extra = { ...pin, childCount: children.total, childPreview: children.items }
      } catch (cause) {
        if (!(cause instanceof ApiError && cause.status === 404)) throw cause
      }
    }
    return reactive({ ...result, extra })
  }

  // 保留当前页和展开范围，不重新执行从通知进入评论区时的定位。
  refreshOnChange(change => change.kind === 'comments' && change.postId === props.post.id, async () => {
    const postId = props.post.id!
    const current = page.value
    await load(() => readPage(current))
    if (error.value || current !== page.value || postId !== props.post.id) return
    for (const [rootId, state] of Object.entries(expanded)) {
      if (!state.page || state.loading || !threads.value.some(root => root.id === rootId)) continue
      const items: Reply[] = []
      for (let i = state.firstPage; i <= state.page; i++) {
        const result = await listReplyChildren(postId, rootId, { page: i, size: pageSize }).catch(() => undefined)
        if (!result || state !== expanded[rootId] || state.loading) return
        items.push(...(result.items ?? []))
        state.total = result.total ?? items.length
      }
      state.items = items
    }
  }, () => paused() || loading.value || Object.values(expanded).some(state => state.loading))

  function resetThreads() {
    activeId.value = undefined
    missingReply.value = false
    focusError.value = false
    for (const key of Object.keys(expanded)) delete expanded[key]
  }

  async function changePage(next: number) {
    resetThreads()
    focusedId.value = undefined
    page.value = next
    await load(() => readPage(next))
    await nextTick()
    locate()
  }

  async function openDiscussion(targetId?: string, compose = false) {
    resetThreads()
    focusedId.value = targetId
    const postId = props.post.id!
    let location: Schema<'ReplyLocation'> | undefined
    await load(async () => {
      if (targetId) {
        try {
          location = await locateReply(postId, targetId)
        } catch (cause) {
          if (!(cause instanceof ApiError && cause.status === 404)) throw cause
        }
      }
      return readPage(Math.floor((location?.rootOffset ?? 0) / pageSize) + 1)
    })
    if (!data.value || error.value || targetId !== focusedId.value || postId !== props.post.id) return
    page.value = data.value.page ?? 1
    const root = threads.value.find(row => row.id === location?.rootId)
    if (root && location?.childOffset != null && location.childOffset >= previewReplies(root).length) {
      await loadChildren(root, Math.floor(location.childOffset / pageSize) + 1)
      if (root.id && expanded[root.id]?.error) focusError.value = true
    }
    if (targetId !== focusedId.value || postId !== props.post.id) return
    const target = root?.id === targetId ? root : root && displayedChildren(root).find(row => row.id === targetId)
    missingReply.value = !!targetId && !target
    if (target && compose && session.identity && props.post.status === 'PUBLISHED') activeId.value = target.id
    await nextTick()
    if (targetId || route.hash === '#post-replies') locate(target?.id)
  }

  function openFromRoute() {
    void openDiscussion(isUuid(route.query.reply) ? route.query.reply : undefined, route.query.compose === '1')
  }

  function retryDiscussion() {
    if (!focusedId.value) return changePage(page.value)
    return openDiscussion(focusedId.value, route.query.compose === '1' && focusedId.value === route.query.reply)
  }

  watch([() => route.query.reply, () => route.query.compose], openFromRoute, { immediate: true })

  function displayedChildren(root: Reply) {
    return expanded[root.id!]?.items ?? previewReplies(root)
  }

  function remainingChildren(root: Reply) {
    const state = expanded[root.id!]
    if (state?.page) return Math.max(0, state.total - state.page * pageSize)
    return Math.max(0, (root.childCount ?? 0) - previewReplies(root).length)
  }

  async function loadChildren(root: Reply, targetPage?: number) {
    if (!props.post.id || !root.id) return
    const id = root.id
    expanded[id] ??= {
      items: previewReplies(root), firstPage: 1, page: 0, total: root.childCount ?? 0, loading: false, error: false
    }
    const state = expanded[id]
    if (state.loading) return
    const nextPage = targetPage ?? state.page + 1
    state.loading = true
    state.error = false
    try {
      const res = await listReplyChildren(props.post.id, id, { page: nextPage, size: pageSize })
      const fetched = res.items ?? []
      state.items = state.page ? mergeReplies(state.items, fetched, nextPage < state.firstPage) : fetched
      state.firstPage = state.page === 0 ? nextPage : Math.min(state.firstPage, nextPage)
      state.page = Math.max(state.page, nextPage)
      state.total = res.total ?? state.items.length
      if (nextPage === 1) {
        root.childPreview = state.items.slice(0, previewSize)
        root.childCount = state.total
      }
    } catch {
      state.error = true
    } finally {
      state.loading = false
    }
  }

  function collapse(root: Reply) {
    const id = root.id!
    const editingChild = expanded[id]?.items.find(row => row.id === activeId.value)
    if (editingChild && !previewReplies(root).some(row => row.id === editingChild.id)) activeId.value = undefined
    delete expanded[id]
  }

  async function refreshAfterRemoval(row: Reply) {
    const id = row.id!
    delete expanded[id]
    if (activeId.value === id) activeId.value = undefined
    if (focusedId.value === id) focusedId.value = undefined
    if (!row.rootReplyId && data.value?.items?.length === 1 && page.value > 1) page.value--
    await load(() => readPage(page.value))
    const root = threads.value.find(item => item.id === row.rootReplyId)
    if (root?.id && expanded[root.id]) {
      const current = Math.min(expanded[root.id].page, Math.ceil((root.childCount ?? 0) / pageSize))
      delete expanded[root.id]
      if (current > 0) await loadChildren(root, current)
    }
  }

  return {
    data, loading, error, page, pageSize, threads, expanded, focusedId, missingReply, focusError, activeId,
    changePage, openDiscussion, retryDiscussion, displayedChildren, remainingChildren, loadChildren,
    collapse, refreshAfterRemoval
  }
}
