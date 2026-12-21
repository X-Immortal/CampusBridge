import axios from 'axios'
import { ApiError } from '@/api/http'
import { clearFeedMemory } from './feedMemory'
import { ref, shallowRef } from 'vue'
import { notify } from '@/composables/notify'

export function errorMessage(error: unknown) {
  return error instanceof Error ? error.message : '操作失败，请稍后再试'
}

export function useRequest<T>() {
  const data = shallowRef<T>()
  const loading = ref(false)
  const error = ref('')
  const notFound = ref(false)
  const errorStatus = ref<number>()
  let sequence = 0

  function reset(value?: T) {
    sequence++
    data.value = value
    loading.value = false
    error.value = ''
    errorStatus.value = undefined
    notFound.value = false
  }

  async function load(request: () => Promise<T>) {
    const current = ++sequence
    loading.value = true
    error.value = ''
    notFound.value = false
    errorStatus.value = undefined
    try {
      const value = await request()
      if (current === sequence) data.value = value
    } catch (cause) {
      if (current === sequence && !axios.isCancel(cause)) {
        error.value = errorMessage(cause)
        errorStatus.value = cause instanceof ApiError ? cause.status : undefined
        notFound.value = errorStatus.value === 404 || errorStatus.value === 410
      }
    } finally {
      if (current === sequence) loading.value = false
    }
  }

  return { data, loading, error, errorStatus, notFound, load, reset }
}

export function useAction() {
  const busy = ref(false)

  async function run(action: () => Promise<unknown>, message?: string) {
    if (busy.value) return false
    busy.value = true
    try {
      await action()
      clearFeedMemory()
      if (message) notify('success', message)
      return true
    } catch (cause) {
      if (!axios.isCancel(cause)) notify('error', errorMessage(cause))
      return false
    } finally {
      busy.value = false
    }
  }

  return { busy, run }
}
