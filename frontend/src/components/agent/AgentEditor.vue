<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { Node, type JSONContent, type Range } from '@tiptap/core'
import Document from '@tiptap/extension-document'
import Paragraph from '@tiptap/extension-paragraph'
import Text from '@tiptap/extension-text'
import HardBreak from '@tiptap/extension-hard-break'
import { UndoRedo } from '@tiptap/extensions'
import { closeHistory } from '@tiptap/pm/history'
import { EditorState, Selection } from '@tiptap/pm/state'
import { exitSuggestion, Suggestion, type SuggestionProps } from '@tiptap/suggestion'
import { EditorContent, useEditor, VueNodeViewRenderer } from '@tiptap/vue-3'
import { searchReferences, type ReferenceGroup } from '@/composables/agent/referenceOptions'
import { referenceLabel, referenceMarkdown, referenceParts, type Reference } from '@/composables/agent/references'
import ReferenceNode from './ReferenceNode.vue'

const props = defineProps<{ placeholder: string }>()
const emit = defineEmits<{ submit: [] }>()
const text = defineModel<string>({ required: true })
const suggestion = shallowRef<Pick<SuggestionProps<ReferenceGroup>, 'query' | 'items' | 'range' | 'loading'>>()

function dismiss() {
  if (suggestion.value && editor.value) exitSuggestion(editor.value.view)
}

function referenceNode(item: Reference): JSONContent {
  return { type: 'reference', attrs: { item } }
}

function inlineContent(value: string) {
  const nodes: JSONContent[] = []
  for (const [i, line] of value.split(/\r?\n/).entries()) {
    if (i) nodes.push({ type: 'hardBreak' })
    for (const part of referenceParts(line)) {
      nodes.push(typeof part === 'string' ? { type: 'text', text: part } : referenceNode(part))
    }
  }
  return nodes
}

function draftContent(value: string) {
  return { type: 'doc', content: [{ type: 'paragraph', content: inlineContent(value) }] }
}

let pickerRange: Range | undefined
function beginPick() {
  pickerRange = suggestion.value?.range
  dismiss()
}

function insert(items: Reference[]) {
  const range = pickerRange ?? suggestion.value?.range
  pickerRange = undefined
  const instance = editor.value
  if (!instance) return
  const { view } = instance
  view.dispatch(closeHistory(view.state.tr))
  instance.commands.insertContentAt(range ?? view.state.selection, items.map(referenceNode))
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
  renderText: ({ node }) => referenceMarkdown(node.attrs.item),
  addNodeView: () => VueNodeViewRenderer(ReferenceNode),
  addProseMirrorPlugins() {
    return [Suggestion<ReferenceGroup>({
      editor: this.editor,
      allowedPrefixes: null,
      allow: ({ state, range }) => !/[\w.]/.test(state.doc.textBetween(Math.max(0, range.from - 1), range.from)),
      minQueryLength: 1,
      debounce: 200,
      items: ({ query }) => searchReferences(query),
      render: () => ({
        onStart: value => { suggestion.value = value },
        onUpdate: value => { suggestion.value = value },
        onExit: () => { suggestion.value = undefined }
      })
    })]
  }
})

const editor = useEditor({
  extensions: [Document, Paragraph, Text, HardBreak, UndoRedo, reference],
  content: draftContent(text.value),
  onCreate: ({ editor }) => editor.commands.setTextSelection(editor.state.doc.content.size - 1),
  editorProps: {
    attributes: { role: 'textbox', 'aria-multiline': 'true', 'aria-label': '给校园助手发消息', placeholder: props.placeholder },
    handleDOMEvents: {
      // Leave IME confirmation to the browser, including when the editor has no active composition yet.
      keydown: (_, event) => event.isComposing || event.keyCode === 229
    },
    handleKeyDown(_, event) {
      if (event.key !== 'Enter' || event.shiftKey) return false
      if (!event.repeat) emit('submit')
      return true
    },
    handlePaste(_, event) {
      const value = event.clipboardData?.getData('text/plain')
      if (value) editor.value?.commands.insertContent(inlineContent(value))
      return true
    }
  },
  onUpdate({ editor }) {
    text.value = editor.getText({ blockSeparator: '\n' })
  }
})

watch(() => props.placeholder, value => editor.value?.view.dom.setAttribute('placeholder', value))
watch(text, value => {
  const instance = editor.value
  if (!instance || value === instance.getText({ blockSeparator: '\n' })) return
  pickerRange = undefined
  dismiss()
  // A replacement draft starts its own undo history.
  const doc = instance.schema.nodeFromJSON(draftContent(value))
  instance.view.updateState(EditorState.create({ doc, plugins: instance.state.plugins, selection: Selection.atEnd(doc) }))
})

defineExpose({
  focus: () => editor.value?.view.focus(),
  insert,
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
  <EditorContent :editor="editor" :class="{ 'is-empty': !text }" />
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
