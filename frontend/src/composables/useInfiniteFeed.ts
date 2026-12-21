import { computed, ref, shallowRef, watch } from 'vue'
import { useSessionStore } from '@/stores/session'
import { clearFeedMemory, feedRevision, getFeedSnapshot, saveFeedSnapshot, type FeedScope } from './feedMemory'
import { errorMessage } from '@/composables/useRequest'

export interface FeedPageResult<T> {
  items?: T[]
  total?: number
  page?: number
  size?: number
}

export function useInfiniteFeed<T>(options: {
  cacheKey?: () => string
  scope?: () => FeedScope
  pageSize?: number
  getKey: (item: T) => string | number
  fetchPage: (page: number, size: number) => Promise<FeedPageResult<T>>
}) {
  const session = useSessionStore()
  const cacheKey = () => options.cacheKey ? `${session.sessionVersion}:${options.cacheKey()}` : undefined
  const pageSize = options.pageSize ?? 12
  const items = shallowRef<T[]>([])
  const total = ref<number>()
  const page = ref(0)
  const loading = ref(false)
  const loadingMore = ref(false)
  const error = ref('')
  const loadMoreError = ref('')
  const hasMore = ref(false)
  let requestSeq = 0
  let listRevision = feedRevision(options.scope?.())
  let retryRefresh = false

  // 按接口上限合并已读页，全部到齐后再替换列表。收藏接口一次返回全部结果。
  async function readLoaded(seq: number) {
    const limit = Math.max(1, page.value) * pageSize
    const size = Math.min(limit, 100)
    const rows: T[] = []
    for (let i = 1; ; i++) {
      const result = await options.fetchPage(i, size)
      const batch = result.items ?? []
      if (seq !== requestSeq || batch.length > size) return result
      rows.push(...batch)
      if (batch.length < size || rows.length >= Math.min(limit, result.total ?? limit)) {
        return { ...result, items: rows.slice(0, limit) }
      }
    }
  }

  async function runFetch(nextPage: number, mode: 'load' | 'append' | 'refresh') {
    const append = mode === 'append'
    const refreshing = mode === 'refresh'
    const seq = ++requestSeq
    const key = cacheKey()
    if (!append) {
      listRevision = feedRevision(options.scope?.())
      error.value = ''
    }
    retryRefresh = false
    loading.value = mode === 'load'
    loadingMore.value = !loading.value
    loadMoreError.value = ''
    try {
      const result = refreshing ? await readLoaded(seq) : await options.fetchPage(nextPage, pageSize)
      if (seq !== requestSeq) return
      const incoming = result.items ?? []
      if (append) {
        const seen = new Set(items.value.map(options.getKey))
        const merged = [...items.value]
        for (const item of incoming) {
          const key = options.getKey(item)
          if (!seen.has(key)) {
            seen.add(key)
            merged.push(item)
          }
        }
        items.value = merged
      } else {
        items.value = incoming
      }
      page.value = refreshing ? Math.max(1, Math.ceil(incoming.length / pageSize)) : nextPage
      total.value = result.total
      if (result.total !== undefined) {
        hasMore.value = items.value.length < result.total && incoming.length > 0
      } else {
        hasMore.value = incoming.length >= (refreshing ? page.value * pageSize : pageSize)
      }
      // 追加新页时，不能把操作前已经失效的前几页重新写回缓存。
      if (key && listRevision === feedRevision(options.scope?.())) saveFeedSnapshot(key, { items: items.value, total: total.value, page: page.value, hasMore: hasMore.value }, options.scope?.())
    } catch (err) {
      if (seq !== requestSeq) return
      const message = errorMessage(err)
      retryRefresh = refreshing
      if ((append || refreshing) && items.value.length) loadMoreError.value = message
      else error.value = message
    } finally {
      if (seq === requestSeq) {
        loading.value = false
        loadingMore.value = false
      }
    }
  }

  function refresh() {
    return runFetch(1, 'refresh')
  }

  function reload() {
    items.value = []
    total.value = undefined
    page.value = 0
    hasMore.value = false
    return runFetch(1, 'load')
  }

  function restore() {
    const key = cacheKey()
    const snapshot = key ? getFeedSnapshot<T>(key) : undefined
    if (!snapshot) return reload()
    requestSeq++
    retryRefresh = false
    listRevision = feedRevision(options.scope?.())
    items.value = snapshot.items
    total.value = snapshot.total
    page.value = snapshot.page
    hasMore.value = snapshot.hasMore
    loading.value = loadingMore.value = false
    error.value = loadMoreError.value = ''
  }

  watch(() => session.sessionVersion, () => { clearFeedMemory(); void reload() })

  function loadMore() {
    if (loading.value || loadingMore.value) return
    if (retryRefresh) return refresh()
    if (hasMore.value) return runFetch(page.value + 1, 'append')
  }

  const empty = computed(() => !loading.value && !error.value && items.value.length === 0)

  return {
    items,
    total,
    loading,
    loadingMore,
    error,
    loadMoreError,
    hasMore,
    empty,
    reload,
    refresh,
    restore,
    loadMore
  }
}
