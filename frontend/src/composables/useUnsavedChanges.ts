import { onBeforeUnmount, onMounted } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate } from 'vue-router'
import { ElMessageBox } from 'element-plus'

export function useUnsavedChanges(
  dirty: () => boolean,
  busy: () => boolean = () => false,
  options: { preserveOnQueryChange?: boolean } = {}
) {
  let pending: Promise<boolean> | undefined
  function confirmDiscard() {
    if (busy()) return Promise.resolve(false)
    if (!dirty()) return Promise.resolve(true)
    pending ??= ElMessageBox.confirm('当前输入尚未保存，离开后将丢失。', '放弃未保存的内容？', {
      confirmButtonText: '继续编辑', cancelButtonText: '放弃修改', type: 'warning',
      closeOnClickModal: false, distinguishCancelAndClose: true
    }).then(() => false, action => action === 'cancel').finally(() => { pending = undefined })
    return pending
  }
  function beforeUnload(event: BeforeUnloadEvent) {
    if (dirty() || busy()) { event.preventDefault(); event.returnValue = '' }
  }
  onMounted(() => window.addEventListener('beforeunload', beforeUnload))
  onBeforeUnmount(() => window.removeEventListener('beforeunload', beforeUnload))
  onBeforeRouteLeave(confirmDiscard)
  onBeforeRouteUpdate((to, from) => {
    if (to.path !== from.path) return confirmDiscard()
    return options.preserveOnQueryChange || JSON.stringify(to.query) === JSON.stringify(from.query) || confirmDiscard()
  })
  return { confirmDiscard }
}
