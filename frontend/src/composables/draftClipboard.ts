const clipboardType = 'application/x-campusbridge-draft'

// 剪贴板携带文本和标识，原图只保留在当前输入框内。
export function createDraftClipboard<T>() {
  let entry: { id: string; content: T } | undefined

  function write(event: ClipboardEvent, content: T, text: string) {
    const data = event.clipboardData
    if (!data) return false
    const id = crypto.getRandomValues(new Uint32Array(4)).join('-')
    data.setData('text/plain', text)
    data.setData(clipboardType, id)
    entry = { id, content }
    event.preventDefault()
    return true
  }

  function read(event: ClipboardEvent) {
    if (!entry || event.clipboardData?.getData(clipboardType) !== entry.id) return
    event.preventDefault()
    return entry.content
  }

  return { write, read }
}
