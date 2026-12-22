import { watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate } from 'vue-router'
import { ElMessageBox } from 'element-plus'

export type DiscardPrompt = { title: string; message: string; keep: string; discard: string }

export function useBeforeUnload(shouldWarn: () => boolean) {
  function warn(event: BeforeUnloadEvent) {
    event.preventDefault()
    event.returnValue = ''
  }
  watch(shouldWarn, (active, _, onCleanup) => {
    if (!active) return
    window.addEventListener('beforeunload', warn)
    onCleanup(() => window.removeEventListener('beforeunload', warn))
  }, { immediate: true, flush: 'sync' })
}

export function useUnsavedChanges(
  dirty: () => boolean,
  busy: () => boolean = () => false,
  options: {
    preserveOnQueryChange?: boolean
    prompt?: DiscardPrompt
  } = {}
) {
  const prompt = options.prompt ?? {
    title: '放弃未保存的内容？', message: '当前输入尚未保存，离开后将丢失。', keep: '继续编辑', discard: '放弃修改'
  }
  let pending: Promise<boolean> | undefined
  function confirmDiscard() {
    if (busy()) return Promise.resolve(false)
    if (!dirty()) return Promise.resolve(true)
    pending ??= ElMessageBox.confirm(prompt.message, prompt.title, {
      confirmButtonText: prompt.keep, cancelButtonText: prompt.discard, type: 'warning',
      closeOnClickModal: false, distinguishCancelAndClose: true
    }).then(() => false, action => action === 'cancel').finally(() => { pending = undefined })
    return pending
  }
  useBeforeUnload(() => dirty() || busy())
  onBeforeRouteLeave(confirmDiscard)
  onBeforeRouteUpdate((to, from) => {
    if (to.path !== from.path) return confirmDiscard()
    return options.preserveOnQueryChange || JSON.stringify(to.query) === JSON.stringify(from.query) || confirmDiscard()
  })
  return { confirmDiscard }
}
