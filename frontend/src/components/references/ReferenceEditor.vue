<script setup lang="ts">
import { computed, shallowRef, watch, toRaw } from 'vue'
import { Node, type JSONContent, type Range } from '@tiptap/core'
import Document from '@tiptap/extension-document'
import Paragraph from '@tiptap/extension-paragraph'
import Text from '@tiptap/extension-text'
import HardBreak from '@tiptap/extension-hard-break'
import { Dropcursor, UndoRedo } from '@tiptap/extensions'
import { closeHistory } from '@tiptap/pm/history'
import { EditorState, Selection } from '@tiptap/pm/state'
import { exitSuggestion, Suggestion, type SuggestionProps } from '@tiptap/suggestion'
import { EditorContent, useEditor, VueNodeViewRenderer } from '@tiptap/vue-3'
import { searchReferences, type ReferenceGroup } from '@/composables/referenceOptions'
import { referenceLabel, referenceMarkdown, referenceParts, type Reference } from '@/composables/references'
import { createDraftImage, maxDraftImages } from './draftImage'
import { structuredClipboard } from './structuredClipboard'
import ReferenceNode from '@/components/references/ReferenceNode.vue'

const props = defineProps<{
  placeholder: string
  label: string
  searchKinds?: readonly Reference['type'][]
  mobileNewline?: boolean
  imageLimit?: number
}>()
const emit = defineEmits<{ submit: [] }>()
type DraftPart = string | Reference | File
const model = defineModel<string | DraftPart[]>({ required: true })
const structured = Array.isArray(model.value)
const suggestion = shallowRef<Pick<SuggestionProps<ReferenceGroup>, 'query' | 'items' | 'range' | 'loading'>>()

function dismiss() {
  if (suggestion.value && editor.value) exitSuggestion(editor.value.view)
}

// File 没有可枚举属性，编辑器比较节点时需要区分不同图片。
let imageId = 0
function inlineContent(parts: DraftPart[]) {
  const nodes: JSONContent[] = []
  for (const part of parts) {
    if (typeof part !== 'string') {
      nodes.push(part instanceof File
        ? { type: 'draftImage', attrs: { item: part, id: ++imageId } }
        : { type: 'reference', attrs: { item: part } })
      continue
    }
    for (const [i, line] of part.split(/\r?\n/).entries()) {
      if (i) nodes.push({ type: 'hardBreak' })
      if (line) nodes.push({ type: 'text', text: line })
    }
  }
  return nodes
}

function draftContent(value: typeof model.value) {
  const parts = typeof value === 'string' ? referenceParts(value) : value
  return { type: 'doc', content: [{ type: 'paragraph', content: inlineContent(parts) }] }
}

function readParts(doc: import('@tiptap/pm/model').Node) {
  const parts: DraftPart[] = []
  doc.descendants((node, pos) => {
    if (node.type.name === 'reference' || node.type.name === 'draftImage') parts.push(node.attrs.item)
    else if (node.isText || node.type.name === 'hardBreak' || (node.isTextblock && pos > 0)) {
      const text = node.text ?? '\n'
      if (typeof parts.at(-1) === 'string') parts[parts.length - 1] += text
      else parts.push(text)
    }
  })
  return parts
}

let pickerRange: Range | undefined
function beginPick() {
  pickerRange = suggestion.value?.range
  dismiss()
}

function insert(items: Reference[]) {
  insertAt(items, pickerRange ?? suggestion.value?.range)
  pickerRange = undefined
}

function insertImages(files: File[], drop?: DragEvent) {
  const view = editor.value?.view
  if (!structured || !view) return
  const position = drop && view.dom.contains(drop.target as HTMLElement)
    ? view.posAtCoords({ left: drop.clientX, top: drop.clientY })?.pos
    : undefined
  insertAt(files, position)
  view.focus()
}

function insertAt(items: Reference[] | File[], range?: Range | number) {
  const instance = editor.value
  if (!instance) return
  const { view } = instance
  view.dispatch(closeHistory(view.state.tr))
  instance.commands.insertContentAt(range ?? view.state.selection, inlineContent(items))
  view.dispatch(closeHistory(view.state.tr))
}

const reference = Node.create({
  name: 'reference',
  group: 'inline',
  inline: true,
  atom: true,
  selectable: false,
  addAttributes: () => ({ item: { default: null } }),
  renderHTML: ({ node }) => ['span', referenceLabel(node.attrs.item)],
  renderText: ({ node }) => structured ? referenceLabel(node.attrs.item) : referenceMarkdown(node.attrs.item),
  addNodeView: () => VueNodeViewRenderer(ReferenceNode),
  addProseMirrorPlugins() {
    return [Suggestion<ReferenceGroup>({
      editor: this.editor,
      allowedPrefixes: null,
      allow: ({ state, range }) => !/[\w.]/.test(state.doc.textBetween(Math.max(0, range.from - 1), range.from)),
      minQueryLength: 1,
      debounce: 200,
      items: ({ query }) => searchReferences(query, props.searchKinds),
      render: () => ({
        onStart: value => { suggestion.value = value },
        onUpdate: value => { suggestion.value = value },
        onExit: () => { suggestion.value = undefined }
      })
    })]
  }
})

let lastUpdate: typeof model.value | undefined
const editor = useEditor({
  extensions: [
    Document, Paragraph, Text, HardBreak, UndoRedo, reference,
    ...(structured ? [
      createDraftImage(() => props.imageLimit ?? maxDraftImages),
      Dropcursor.configure({ width: 2, color: 'var(--color-brand)' })
    ] : [])
  ],
  content: draftContent(model.value),
  onCreate: ({ editor }) => editor.commands.setTextSelection(editor.state.doc.content.size - 1),
  editorProps: {
    attributes: { role: 'textbox', 'aria-multiline': 'true', 'aria-label': props.label, placeholder: props.placeholder },
    handleDOMEvents: {
      ...(structured ? structuredClipboard() : {}),
      // Leave IME confirmation to the browser, including when the editor has no active composition yet.
      keydown: (_, event) => event.isComposing || event.keyCode === 229
    },
    handleKeyDown(_, event) {
      if (event.key !== 'Enter' || event.shiftKey) return false
      if (props.mobileNewline && window.matchMedia('(pointer: coarse)').matches && !event.ctrlKey && !event.metaKey) return false
      if (!event.repeat) emit('submit')
      return true
    },
    handlePaste(_, event) {
      const value = event.clipboardData?.getData('text/plain')
      if (value) editor.value?.commands.insertContent(inlineContent(structured ? [value] : referenceParts(value)))
      return true
    }
  },
  onUpdate({ editor }) {
    lastUpdate = structured ? readParts(editor.state.doc) : editor.getText({ blockSeparator: '\n' })
    model.value = lastUpdate
  }
})

watch(() => props.placeholder, value => editor.value?.view.dom.setAttribute('placeholder', value))
watch(model, value => {
  const instance = editor.value
  if (!instance || toRaw(value) === lastUpdate) return
  lastUpdate = undefined
  pickerRange = undefined
  dismiss()
  // A replacement draft starts its own undo history.
  const doc = instance.schema.nodeFromJSON(draftContent(value))
  instance.view.updateState(EditorState.create({ doc, plugins: instance.state.plugins, selection: Selection.atEnd(doc) }))
})

defineExpose({
  focus: () => editor.value?.view.focus(),
  insert,
  insertImages,
  beginPick,
  endPick: () => { pickerRange = undefined },
  suggestion: computed(() => {
    if (!suggestion.value) return
    const { query, items, loading } = suggestion.value
    return { query, items, loading }
  }),
  dismiss
})
</script>

<template>
  <EditorContent :editor="editor" :class="{ 'is-empty': !model.length }" />
</template>

<style scoped>
:deep(.tiptap p) { margin: 0; }
.is-empty :deep(.tiptap)::before {
  content: attr(placeholder);
  float: left;
  height: 0;
  color: var(--color-text-muted);
  pointer-events: none;
}
</style>
