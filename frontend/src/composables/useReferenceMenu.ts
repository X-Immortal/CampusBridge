import { computed, ref, useTemplateRef } from 'vue'
import type { Reference } from './references'
import type ReferenceEditor from '@/components/references/ReferenceEditor.vue'
import type ReferenceMenu from '@/components/references/ReferenceMenu.vue'

export function useReferenceMenu() {
  const editor = ref<InstanceType<typeof ReferenceEditor>>()
  const menu = useTemplateRef<InstanceType<typeof ReferenceMenu>>('menu')
  const adding = ref(false)
  const picking = ref<Reference['type']>()
  const menuOpen = computed(() => adding.value || !!editor.value?.suggestion)

  function closeMenu() {
    adding.value = false
    editor.value?.dismiss()
  }

  function pick(kind: Reference['type']) {
    picking.value = kind
    adding.value = false
    editor.value?.beginPick()
  }

  function closePicker() {
    picking.value = undefined
    editor.value?.endPick()
    editor.value?.focus()
  }

  function menuKey(event: KeyboardEvent) {
    if (!menu.value || event.isComposing || event.keyCode === 229 || event.shiftKey) return
    if (event.key === 'Escape' || event.key === 'Tab') closeMenu()
    else if (!menu.value.navigate(event.key)) return
    if (event.key !== 'Tab') {
      event.preventDefault()
      event.stopPropagation()
    }
  }

  return { editor, adding, picking, menuOpen, closeMenu, pick, closePicker, menuKey }
}
