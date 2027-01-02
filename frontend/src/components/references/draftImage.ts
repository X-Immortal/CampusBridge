import { Node } from '@tiptap/core'
import { closeHistory } from '@tiptap/pm/history'
import type { Fragment, Slice } from '@tiptap/pm/model'
import { Plugin } from '@tiptap/pm/state'
import type { EditorView } from '@tiptap/pm/view'
import { VueNodeViewRenderer } from '@tiptap/vue-3'
import { notify } from '@/composables/notify'
import { createDraftClipboard } from '@/composables/draftClipboard'
import DraftImageNode from './DraftImageNode.vue'

export const maxDraftImages = 9

function imageCount(content: Fragment) {
  let count = 0
  content.descendants(node => {
    if (node.type.name === 'draftImage') count++
  })
  return count
}

export const draftImage = Node.create({
  name: 'draftImage',
  group: 'inline',
  inline: true,
  atom: true,
  draggable: true,
  addAttributes: () => ({ item: { default: null }, id: { default: null } }),
  renderHTML: () => ['span', '[图片]'],
  renderText: () => '[图片]',
  addNodeView: () => VueNodeViewRenderer(DraftImageNode),
  addProseMirrorPlugins() {
    const clipboard = createDraftClipboard<Slice>()

    function copy(view: EditorView, event: ClipboardEvent) {
      const slice = view.state.selection.content()
      if (!imageCount(slice.content)) return false
      if (!clipboard.write(event, slice, view.serializeForClipboard(slice).text)) return false
      if (event.type === 'cut') view.dispatch(closeHistory(view.state.tr.deleteSelection()).scrollIntoView())
      return true
    }

    return [new Plugin({
      props: {
        handleDOMEvents: {
          copy,
          cut: copy,
          paste(view, event) {
            const slice = clipboard.read(event)
            if (!slice) return false
            view.dispatch(closeHistory(view.state.tr.replaceSelection(slice)).scrollIntoView())
            return true
          }
        }
      },
      filterTransaction(tr) {
        if (!tr.docChanged || imageCount(tr.doc.content) <= maxDraftImages) return true
        notify('warning', '每条私信最多发送 ' + maxDraftImages + ' 张图片')
        return false
      }
    })]
  }
})
