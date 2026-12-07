import { ref, watch } from 'vue'
import { useRequest } from './useRequest'

export function useAdminPage<T extends { total?: number; size?: number }>(fetchPage: (page: number) => Promise<T>) {
  const page = ref(1)
  const list = useRequest<T>()

  async function reload() {
    const requestedPage = page.value
    await list.load(() => fetchPage(requestedPage))
    if (page.value !== requestedPage || list.loading.value || list.error.value || !list.data.value) return
    const { size = 20, total = 0 } = list.data.value
    const lastPage = Math.max(1, Math.ceil(total / size))
    if (page.value > lastPage) page.value = lastPage
  }

  function reset() {
    if (page.value === 1) void reload()
    else page.value = 1
  }

  watch(page, reload, { immediate: true })
  return { ...list, page, reload, reset }
}
