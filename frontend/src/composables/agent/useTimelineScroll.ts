import { nextTick, onBeforeUnmount, onMounted, useTemplateRef, watch } from 'vue'
import type { Conversation } from './thread'

export function useTimelineScroll(thread: Conversation) {
  const { view } = thread
  const scroller = useTemplateRef<HTMLElement>('scroller')
  const content = useTemplateRef<HTMLElement>('content')
  const space = useTemplateRef<HTMLElement>('space')

  // 新发消息停在顶部，回复增长时逐步占用下方留白。
  function reserveReplySpace() {
    const list = content.value!
    const anchor = list.querySelector<HTMLElement>('[data-anchor]')
    const inset = parseFloat(getComputedStyle(list).paddingTop)
    const height = anchor ? scroller.value!.clientHeight - (list.offsetHeight - anchor.offsetTop + inset) : 0
    space.value!.style.height = Math.max(0, height) + 'px'
  }

  let restoring = !view.follow

  function cancelRestore() {
    restoring = false
  }

  function latest() {
    restoring = false
    view.follow = true
    if (scroller.value) scroller.value.scrollTop = scroller.value.scrollHeight
  }

  function scroll() {
    const el = scroller.value
    if (!el || restoring) return
    view.top = el.scrollTop
    view.follow = el.scrollHeight - el.scrollTop - el.clientHeight < 40
  }

  async function earlier() {
    const el = scroller.value!
    const height = el.scrollHeight
    const top = el.scrollTop
    await thread.loadOlder()
    await nextTick()
    el.scrollTop = top + el.scrollHeight - height
  }

  let observer: ResizeObserver
  onMounted(() => {
    const el = scroller.value!
    observer = new ResizeObserver(() => {
      reserveReplySpace()
      if (view.follow && !view.older) latest()
      else if (restoring) {
        // Markdown 和内嵌界面异步展开后，再恢复离开前的位置。
        el.scrollTop = view.top
        if (Math.abs(el.scrollTop - view.top) < 1) restoring = false
      }
    })
    observer.observe(content.value!)
    observer.observe(el)
  })
  watch(() => view.anchorId, () => {
    reserveReplySpace()
    if (view.follow) latest()
  }, { flush: 'post' })
  onBeforeUnmount(() => observer.disconnect())

  return { scroll, latest, earlier, cancelRestore }
}
