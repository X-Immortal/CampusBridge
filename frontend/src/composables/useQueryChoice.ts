import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

export function useQueryChoice<T extends string>(key: string, values: readonly T[], fallback?: T) {
  const route = useRoute()
  const router = useRouter()
  return computed<T | undefined>({
    get: () => {
      const value = route.query[key]
      return typeof value === 'string' && values.includes(value as T) ? value as T : fallback
    },
    set: value => {
      void router.replace({ query: { ...route.query, [key]: value === fallback ? undefined : value } })
    }
  })
}
