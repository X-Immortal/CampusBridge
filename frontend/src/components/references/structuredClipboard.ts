import { closeHistory } from '@tiptap/pm/history'
import type { Slice } from '@tiptap/pm/model'
import type { EditorView } from '@tiptap/pm/view'
import { createDraftClipboard } from '@/composables/draftClipboard'

export function structuredClipboard() {
  const clipboard = createDraftClipboard<Slice>()

  function copy(view: EditorView, event: ClipboardEvent) {
    const slice = view.state.selection.content()
    let structured = false
    slice.content.descendants(node => {
      if (node.type.name === 'draftImage' || node.type.name === 'reference') structured = true
    })
    if (!structured || !clipboard.write(event, slice, view.serializeForClipboard(slice).text)) return false
    if (event.type === 'cut') view.dispatch(closeHistory(view.state.tr.deleteSelection()).scrollIntoView())
    return true
  }

  function paste(view: EditorView, event: ClipboardEvent) {
    const slice = clipboard.read(event)
    if (!slice) return false
    view.dispatch(closeHistory(view.state.tr.replaceSelection(slice)).scrollIntoView())
    return true
  }

  return { copy, cut: copy, paste }
}
