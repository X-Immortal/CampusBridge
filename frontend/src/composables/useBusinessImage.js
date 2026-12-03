import { ref, watch } from 'vue'
import { fetchBusinessImage } from '../services/imageFiles.js'

export function useBusinessImage(source, tokenSource, requireAuth = true) {
  const imageUrl = ref('')
  const error = ref('')
  watch([source, tokenSource], async ([src, token], _, onCleanup) => {
    const controller = new AbortController()
    let objectUrl = ''
    let active = true
    imageUrl.value = ''
    error.value = ''
    onCleanup(() => {
      active = false
      controller.abort()
      if (objectUrl) URL.revokeObjectURL(objectUrl)
      imageUrl.value = ''
    })
    if (!src || (requireAuth && !token)) return
    try {
      const blob = await fetchBusinessImage(src, token, { signal: controller.signal, requireAuth })
      if (!active) return
      objectUrl = URL.createObjectURL(blob)
      imageUrl.value = objectUrl
    } catch (failure) {
      if (active && failure.name !== 'AbortError') error.value = failure.message
    }
  }, { immediate: true })
  return { imageUrl, error }
}
