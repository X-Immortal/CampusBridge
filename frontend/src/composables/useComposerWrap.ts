import { ref, useTemplateRef, watch } from 'vue'

// 展开后编辑器占满整行，仍按两侧按钮之间的宽度判断能否收回单行。
export function useComposerWrap() {
  const measure = useTemplateRef<HTMLElement>('measure')
  const wrapped = ref(false)
  watch(measure, (element, _, cleanup) => {
    if (!element) return
    const observer = new ResizeObserver(([entry]) => {
      wrapped.value = entry.contentRect.height > Math.ceil(parseFloat(getComputedStyle(element).lineHeight))
    })
    observer.observe(element)
    cleanup(() => observer.disconnect())
  })
  return wrapped
}
