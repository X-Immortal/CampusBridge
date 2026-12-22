import { computed, watch, type Ref, type WatchSource } from 'vue'
import { useRoute, useRouter, type LocationQuery, type LocationQueryRaw } from 'vue-router'

type PageInfo = { page?: number; total?: number; size?: number }

// 只在新结果到达时校正页码，翻页过程中仍保留上次查询的数据。
export function usePageBounds(page: Ref<number>, data: WatchSource<PageInfo | undefined>, fallbackSize = 20) {
  watch(data, result => {
    if (result?.total == null || (result.page != null && result.page !== page.value)) return
    const last = Math.max(1, Math.ceil(result.total / (result.size ?? fallbackSize)))
    if (page.value > last) page.value = last
  })
}

export function useQueryPage(queryForPage: (query: LocationQuery) => LocationQueryRaw = query => query) {
  const route = useRoute()
  const router = useRouter()
  return computed({
    get: () => {
      const raw = route.query.page
      const value = typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : 0
      // PageQuery.page 的接口类型是 int32。
      return value > 0 && value <= 2_147_483_647 ? value : 1
    },
    set: value => {
      void router.replace({ query: { ...queryForPage(route.query), page: value > 1 ? value : undefined } })
    }
  })
}
