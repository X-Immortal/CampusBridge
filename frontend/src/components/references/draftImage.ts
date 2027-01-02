import { Node } from '@tiptap/core'
import type { Fragment } from '@tiptap/pm/model'
import { Plugin } from '@tiptap/pm/state'
import { VueNodeViewRenderer } from '@tiptap/vue-3'
import { notify } from '@/composables/notify'
import DraftImageNode from './DraftImageNode.vue'

export const maxDraftImages = 9

function imageCount(content: Fragment) {
  let count = 0
  content.descendants(node => {
    if (node.type.name === 'draftImage') count++
  })
  return count
}

export const createDraftImage = (imageLimit: () => number) => Node.create({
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
    return [new Plugin({
      filterTransaction(tr) {
        if (!tr.docChanged || imageCount(tr.doc.content) <= imageLimit()) return true
        notify('warning', imageLimit() < maxDraftImages
          ? '还有图片正在发送，请稍后再添加'
          : '每条私信最多发送 ' + maxDraftImages + ' 张图片')
        return false
      }
    })]
  }
})
