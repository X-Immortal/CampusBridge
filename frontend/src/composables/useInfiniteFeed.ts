import { computed, ref, shallowRef } from 'vue'
import { errorMessage } from '@/composables/useRequest'

export interface FeedPageResult<T> {
  items?: T[]
  total?: number
  page?: number
  size?: number
}

export function useInfiniteFeed<T>(options: {
  pageSize?: number
  getKey: (item: T) => string | number
  fetchPage: (page: number, size: number) => Promise<FeedPageResult<T>>
}) {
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

  async function runFetch(nextPage: number, append: boolean) {
    const seq = ++requestSeq
    if (append) {
      loadingMore.value = true
      loadMoreError.value = ''
    } else {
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
    loadMore
  }
}
