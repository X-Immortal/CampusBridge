<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search, X } from '@lucide/vue'

/** 顶栏搜索始终落在发现页：浏览页已合并，工作台各页保留自己的关键词筛选。 */
type SearchScope = 'home' | 'tasks' | 'posts' | 'my-posts' | 'marked-posts' | 'replied-posts'

const route = useRoute()
const router = useRouter()
const query = ref('')

const workspaceRoutes: SearchScope[] = ['my-posts', 'marked-posts', 'replied-posts']

const destination = computed<SearchScope>(() => {
  const name = String(route.name ?? '') as SearchScope
  return workspaceRoutes.includes(name) ? name : 'home'
})

const view = computed(() => {
  const raw = route.query.view
  return typeof raw === 'string' ? raw : undefined
})

const placeholder = computed(() => {
  switch (destination.value) {
    case 'my-posts': return '搜索我的帖子…'
    case 'marked-posts': return '搜索我收藏的帖子…'
    case 'replied-posts': return '搜索我回复过的帖子…'
    default:
      if (view.value === 'tasks') return '搜索互助任务…'
      if (view.value === 'posts') return '搜索校园帖子…'
      return '搜索全站任务和帖子…'
  }
})

const activeQuery = computed(() => route.name === destination.value ? route.query.q : undefined)
watch(activeQuery, value => { query.value = typeof value === 'string' ? value : '' }, { immediate: true })

function search(event?: KeyboardEvent) {
  if (event?.isComposing) return
  event?.preventDefault()
  const samePage = route.name === 'home' || route.name === destination.value
  const base = samePage ? route.query : {}
  void router.push({ name: destination.value, query: { ...base, q: query.value.trim() || undefined } })
}

function clear() {
  const hasQuery = Boolean(activeQuery.value)
  query.value = ''
  if (hasQuery) search()
}
</script>

<template>
  <form class="global-search" role="search" @submit.prevent="search()">
    <input
      v-model="query"
      type="search"
      class="global-search__input"
      :placeholder="placeholder"
      :aria-label="placeholder"
      enterkeyhint="search"
      @keydown.enter="search"
    />

    <button v-if="query" type="button" class="global-search__icon-btn" aria-label="清除搜索" @click="clear">
      <X :size="15" aria-hidden="true" />
    </button>

    <button type="submit" class="global-search__icon-btn global-search__submit" aria-label="执行搜索">
      <Search :size="16" aria-hidden="true" />
    </button>
  </form>
</template>

<style scoped>
.global-search {
  display: flex;
  align-items: center;
  width: 100%;
  min-width: 0;
  max-width: 460px;
  height: 36px;
  padding: 0 4px 0 10px;
  border: 1px solid var(--control-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.global-search:focus-within {
  border-color: var(--color-brand);
  box-shadow: 0 0 0 2px var(--color-brand-glow);
}

.global-search__input {
  flex: 1;
  width: 100%;
  min-width: 0;
  height: 100%;
  border: 0;
  outline: none;
  background: transparent;
  color: var(--color-text);
  font-size: var(--font-size-sm);
}

.global-search__input::placeholder {
  color: var(--color-text-placeholder);
}

.global-search__input::-webkit-search-cancel-button {
  display: none;
}

.global-search__icon-btn {
  flex: 0 0 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-muted);
  outline: none;
  transition: color var(--transition-fast), background-color var(--transition-fast);
}

.global-search__icon-btn:hover {
  color: var(--color-brand);
  background: var(--color-surface-hover);
}

.global-search__submit {
  color: var(--color-text-secondary);
}
</style>
