import { nextTick, onBeforeUnmount, onMounted, ref, useTemplateRef, watch, type Ref } from 'vue'
import type { Conversation } from './thread'

export function useTimelineScroll(thread: Conversation, reducedMotion: Ref<boolean>) {
  const { view, log } = thread
  const scroller = useTemplateRef<HTMLElement>('scroller')
  const content = useTemplateRef<HTMLElement>('content')
  const space = useTemplateRef<HTMLElement>('space')
  const moving = ref(false)
  let frame = 0
  let restoring = !view.follow
  let spaceLimit = Infinity

  // 新发消息停在顶部，回复增长时逐步占用下方留白。
  function reserveReplySpace() {
    const list = content.value!
    const anchor = list.querySelector<HTMLElement>('[data-anchor]')
    const inset = parseFloat(getComputedStyle(list).paddingTop)
    const height = anchor ? scroller.value!.clientHeight - (list.offsetHeight - anchor.offsetTop + inset) : 0
    space.value!.style.height = Math.max(0, Math.min(height, spaceLimit)) + 'px'
    return anchor
  }

  function interrupt() {
    restoring = false
    if (!moving.value) return
    cancelAnimationFrame(frame)
    moving.value = false
    view.follow = false
    scroll()
  }

  function latest() {
    interrupt()
    view.follow = true
    const el = scroller.value
    if (el) {
      // 收起动画的位移会暂时增大 scrollHeight，跟随实际排版的底部。
      el.scrollTop = content.value!.offsetHeight + space.value!.offsetHeight - el.clientHeight
      view.top = el.scrollTop
    }
  }

  function scroll() {
    const el = scroller.value
    if (!el || restoring || moving.value || (view.follow && el.scrollTop === view.top)) return
    // 短回复结束后，向上翻过的占位不再撑高时间线。
    if (el.scrollTop < view.top && log.state === 'idle' && !view.busy && space.value!.offsetHeight) {
      spaceLimit = Math.max(0, el.scrollTop + el.clientHeight - content.value!.offsetHeight)
      space.value!.style.height = spaceLimit + 'px'
    }
    view.top = el.scrollTop
    view.follow = el.scrollHeight - el.scrollTop - el.clientHeight < 40
  }

  // 手动展开时保持阅读位置，按新布局判断是否还在底部。
  async function changeLayout(change: () => void) {
    interrupt()
    const list = content.value!
    const before = new Map<Element, number>()
    if (!reducedMotion.value) {
      for (const row of list.children) before.set(row, row.getBoundingClientRect().top)
    }
    change()
    await nextTick()
    const el = scroller.value
    if (!el) return
    reserveReplySpace()
    view.top = el.scrollTop
    view.follow = el.scrollHeight - view.top - el.clientHeight < 1
    if (!before.size) return

    const { top, bottom } = el.getBoundingClientRect()
    const timing = { duration: 180, easing: 'cubic-bezier(.2,.75,.25,1)' }
    for (const row of list.children) {
      const rect = row.getBoundingClientRect()
      const from = before.get(row)
      if (from == null) {
        if (rect.top < bottom) row.animate([{ opacity: 0 }, { opacity: 0, offset: 0.5 }, { opacity: 1 }], timing)
      } else if (from !== rect.top && Math.min(from, rect.top) < bottom && Math.max(from, rect.top) + rect.height > top) {
        row.animate([{ translate: '0 ' + (from - rect.top) + 'px' }, { translate: 'none' }], timing)
      }
    }
  }

  function showTurn() {
    const el = scroller.value!
    cancelAnimationFrame(frame)
    moving.value = false
    spaceLimit = Infinity
    const anchor = reserveReplySpace()
    if (!view.follow) return
    restoring = false
    if (!anchor || reducedMotion.value) return latest()

    // 先露出刚发出的气泡，再把这一轮平滑移到顶部。输入框收起时视口高度也会变化。
    const from = Math.max(el.scrollTop, anchor.offsetTop + anchor.offsetHeight + 12 - el.clientHeight)
    el.scrollTop = from
    if (el.scrollHeight - el.clientHeight <= el.scrollTop + 1) return latest()
    moving.value = true
    const start = performance.now() + 100
    function step(now: number) {
      const t = Math.max(0, (now - start) / 420)
      if (t >= 1) {
        moving.value = false
        latest()
        return
      }
      const progress = 1 - (1 - t) ** 3
      el.scrollTop = from + (el.scrollHeight - el.clientHeight - from) * progress
      frame = requestAnimationFrame(step)
    }
    frame = requestAnimationFrame(step)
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
      if (moving.value) return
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
  watch(() => view.anchorId, showTurn, { flush: 'post' })
  onBeforeUnmount(() => {
    cancelAnimationFrame(frame)
    observer.disconnect()
  })

  return { scroll, latest, earlier, interrupt, moving, changeLayout }
}
