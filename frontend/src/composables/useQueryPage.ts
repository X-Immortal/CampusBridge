import { computed } from 'vue'
import { useRoute, useRouter, type LocationQuery, type LocationQueryRaw } from 'vue-router'

export function useQueryPage(queryForPage: (query: LocationQuery) => LocationQueryRaw = query => query) {
  const route = useRoute()
  const router = useRouter()
  return computed({
    get: () => {
      const raw = route.query.page
      const value = typeof raw === 'string' ? Number(raw) : NaN
      return Number.isSafeInteger(value) && value > 0 ? value : 1
    },
    set: value => {
      void router.replace({ query: { ...queryForPage(route.query), page: value > 1 ? value : undefined } })
    }
  })
}
