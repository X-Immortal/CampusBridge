import { computed, ref, shallowRef, watch } from 'vue'
import { useSessionStore } from '@/stores/session'
import { clearFeedMemory, feedRevision, getFeedSnapshot, saveFeedSnapshot } from './feedMemory'
import { errorMessage } from '@/composables/useRequest'

export interface FeedPageResult<T> {
  items?: T[]
  total?: number
  page?: number
  size?: number
}

export function useInfiniteFeed<T>(options: {
  cacheKey?: () => string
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
  let listRevision = feedRevision()

  async function runFetch(nextPage: number, append: boolean) {
    const seq = ++requestSeq
    const key = cacheKey()
    if (append) {
      loadingMore.value = true
      loadMoreError.value = ''
    } else {
      listRevision = feedRevision()
      loading.value = true
      loadingMore.value = false
      error.value = ''
      loadMoreError.value = ''
    }
    try {
      const result = await options.fetchPage(nextPage, pageSize)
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
      page.value = nextPage
      total.value = result.total
      if (result.total !== undefined) {
        hasMore.value = items.value.length < result.total && incoming.length > 0
      } else {
        hasMore.value = incoming.length >= pageSize
      }
      // 追加新页时，不能把操作前已经失效的前几页重新写回缓存。
      if (key && listRevision === feedRevision()) saveFeedSnapshot(key, { items: items.value, total: total.value, page: page.value, hasMore: hasMore.value })
    } catch (err) {
      if (seq !== requestSeq) return
      const message = errorMessage(err)
      if (append) loadMoreError.value = message
      else error.value = message
    } finally {
      if (seq === requestSeq) {
        loading.value = false
        loadingMore.value = false
      }
    }
  }

  function reload() {
    items.value = []
    total.value = undefined
    page.value = 0
    hasMore.value = false
    return runFetch(1, false)
  }

  function restore() {
    const key = cacheKey()
    const snapshot = key ? getFeedSnapshot<T>(key) : undefined
    if (!snapshot) return reload()
    requestSeq++
    listRevision = feedRevision()
    items.value = snapshot.items
    total.value = snapshot.total
    page.value = snapshot.page
    hasMore.value = snapshot.hasMore
    loading.value = loadingMore.value = false
    error.value = loadMoreError.value = ''
  }

  watch(() => session.sessionVersion, () => { clearFeedMemory(); void reload() })

  function loadMore() {
    if (loading.value || loadingMore.value || !hasMore.value) return
    return runFetch(page.value + 1, true)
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
    restore,
    loadMore
  }
}
