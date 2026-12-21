import { onScopeDispose, shallowRef, watch, type WatchSource } from 'vue'

export function useFilePreviews(files: WatchSource<readonly File[]>) {
  const urls = new Map<File, string>()
  const previews = shallowRef<string[]>([])

  // 调整配图顺序时复用原地址，只释放已移除的文件。
  watch(files, selected => {
    for (const [file, url] of urls) {
      if (!selected.includes(file)) {
        URL.revokeObjectURL(url)
        urls.delete(file)
      }
    }
    previews.value = selected.map(file => {
      const url = urls.get(file) ?? URL.createObjectURL(file)
      urls.set(file, url)
      return url
    })
  }, { immediate: true })

  onScopeDispose(() => {
    for (const url of urls.values()) URL.revokeObjectURL(url)
  })
  return previews
}
