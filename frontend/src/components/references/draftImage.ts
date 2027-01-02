import { Node } from '@tiptap/core'
import { closeHistory } from '@tiptap/pm/history'
import type { Fragment, Slice } from '@tiptap/pm/model'
import { Plugin } from '@tiptap/pm/state'
import type { EditorView } from '@tiptap/pm/view'
import { VueNodeViewRenderer } from '@tiptap/vue-3'
import { notify } from '@/composables/notify'
import DraftImageNode from './DraftImageNode.vue'

export const maxDraftImages = 9
const clipboardType = 'application/x-campusbridge-draft'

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
    // 剪贴板只携带标识，原文件随当前编辑器的选区副本保留。
    let clipboard: { id: string; slice: Slice } | undefined

    function copy(view: EditorView, event: ClipboardEvent) {
      const data = event.clipboardData
      const slice = view.state.selection.content()
      clipboard = undefined
      if (!data || !imageCount(slice.content)) return false

      const id = crypto.getRandomValues(new Uint32Array(4)).join('-')
      data.setData('text/plain', view.serializeForClipboard(slice).text)
      data.setData(clipboardType, id)
      clipboard = { id, slice }
      event.preventDefault()
      if (event.type === 'cut') view.dispatch(closeHistory(view.state.tr.deleteSelection()).scrollIntoView())
      return true
    }

    return [new Plugin({
      props: {
        handleDOMEvents: {
          copy,
          cut: copy,
          paste(view, event) {
            if (!clipboard || event.clipboardData?.getData(clipboardType) !== clipboard.id) return false
            event.preventDefault()
            view.dispatch(closeHistory(view.state.tr.replaceSelection(clipboard.slice)).scrollIntoView())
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
