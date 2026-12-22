import { computed, onActivated, onDeactivated, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useMediaQuery } from './useMediaQuery'
import { usePageBounds } from './useQueryPage'
import { useRequest } from './useRequest'

export function useAdminPage<T extends { total?: number; size?: number }>(fetchPage: (page: number) => Promise<T>) {
  const page = ref(1)
  const list = useRequest<T>()

  usePageBounds(page, list.data)
  const reload = () => list.load(() => fetchPage(page.value))

  function reset() {
    if (page.value === 1) void reload()
    else page.value = 1
  }

  let revisit = false
  onDeactivated(() => { revisit = true })
  onActivated(() => { if (revisit) void reload() })
  watch(page, reload, { immediate: true })
  return { ...list, page, reload, reset }
}

export function useAdminQueue(name: string) {
  const router = useRouter()
  return () => {
    const back = router.options.history.state.back
    if (typeof back === 'string' && router.resolve(back).name === name) router.back()
    else void router.replace({ name })
  }
}

export function useCaseColumns() {
  const compact = useMediaQuery('(max-width: 680px), (min-width: 861px) and (max-width: 980px)')
  return computed(() => compact.value ? 1 : 2)
}

export function useCompactReportList() {
  return useMediaQuery('(max-width: 1140px)')
}
