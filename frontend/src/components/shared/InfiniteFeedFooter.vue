<script setup lang="ts">
import { onMounted, onUnmounted, ref, watchEffect } from 'vue'
import { ArrowUp, ChevronDown, Loader2 } from '@lucide/vue'

const props = withDefaults(defineProps<{
  count: number
  total?: number
  hasMore: boolean
  loading: boolean
  loadingMore: boolean
  error?: string
  itemLabel?: string
}>(), {
  itemLabel: '条内容'
})

const emit = defineEmits<{ loadMore: [] }>()

const sentinel = ref<HTMLElement>()
const showBackTop = ref(false)
const exceedsScreen = ref(false)

watchEffect(cleanup => {
  const footer = sentinel.value
  if (!footer || props.hasMore || props.loading) return
  const measure = () => {
    exceedsScreen.value = footer.getBoundingClientRect().top + window.scrollY > window.innerHeight
  }
  const observer = new ResizeObserver(measure)
  observer.observe(document.body)
  window.addEventListener('resize', measure)
  measure()
  cleanup(() => {
    observer.disconnect()
    window.removeEventListener('resize', measure)
  })
}, { flush: 'post' })

function updateBackTop() {
  showBackTop.value = window.scrollY > 480
}

function backToTop() {
  const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  window.scrollTo({ top: 0, behavior: reduced ? 'instant' : 'smooth' })
}

onMounted(() => {
  updateBackTop()
  window.addEventListener('scroll', updateBackTop, { passive: true })
})

onUnmounted(() => {
  window.removeEventListener('scroll', updateBackTop)
})

watchEffect(onCleanup => {
  if (!props.count || props.loading || props.loadingMore || props.error || !props.hasMore || !sentinel.value) return
  if (typeof IntersectionObserver === 'undefined') return
  const observer = new IntersectionObserver(entries => {
    if (entries.some(entry => entry.isIntersecting)) emit('loadMore')
  }, { rootMargin: '240px 0px' })
  observer.observe(sentinel.value)
  onCleanup(() => observer.disconnect())
}, { flush: 'post' })
</script>

<template>
  <div v-if="count > 0" ref="sentinel" class="feed-footer">
    <template v-if="error">
      <p class="feed-footer__status feed-footer__status--error" role="alert">{{ error }}</p>
      <button type="button" class="quiet-control" @click="emit('loadMore')">重新加载</button>
    </template>
    <template v-else-if="loadingMore">
      <p class="feed-footer__status" role="status">
        <Loader2 :size="15" class="spin" aria-hidden="true" />
        正在加载更多…
      </p>
    </template>
    <template v-else-if="hasMore">
      <button type="button" class="quiet-control feed-footer__more" @click="emit('loadMore')">
        加载更多 <ChevronDown :size="15" aria-hidden="true" />
      </button>
      <span class="feed-footer__count tabular">已显示 {{ count }}<template v-if="total !== undefined"> / {{ total }}</template> {{ itemLabel }}</span>
    </template>
    <p v-else-if="exceedsScreen" class="feed-footer__status tabular" role="status">
      已显示全部 {{ count }} {{ itemLabel }}
    </p>
  </div>

  <button
    v-if="showBackTop"
    type="button"
    class="back-top-btn"
    aria-label="回到顶部"
    data-tip="回到顶部"
    @click="backToTop"
  >
    <ArrowUp :size="18" aria-hidden="true" />
  </button>
</template>

<style scoped>
.feed-footer {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 20px 0 8px;
  color: var(--color-text-muted);
  font-size: var(--font-size-xs);
}

.feed-footer:empty { padding: 0; }

.feed-footer__status {
  margin: 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.feed-footer__status--error {
  color: var(--color-danger-text);
}

.feed-footer__more {
  min-width: 132px;
}

.feed-footer__count {
  color: var(--color-text-muted);
}

.spin {
  animation: feed-spin 0.9s linear infinite;
}

@keyframes feed-spin {
  to {
    transform: rotate(360deg);
  }
}

.back-top-btn {
  position: fixed;
  z-index: 30;
  right: max(20px, env(safe-area-inset-right));
  bottom: max(24px, env(safe-area-inset-bottom));
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border: var(--card-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  box-shadow: var(--shadow-card);
  transition: color var(--transition-fast), border-color var(--transition-fast), transform var(--transition-fast);
}

.back-top-btn:hover {
  color: var(--color-brand);
  border-color: var(--color-brand);
  transform: translateY(-2px);
}
</style>
