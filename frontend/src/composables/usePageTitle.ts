import { watchEffect } from 'vue'

export function usePageTitle(title: () => string | undefined) {
  watchEffect(onCleanup => {
    const text = title()?.trim()
    if (!text) return
    const previous = document.title
    document.title = `${text} · CampusBridge`
    onCleanup(() => { document.title = previous })
  })
}
