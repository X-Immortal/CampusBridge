<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search, X } from '@lucide/vue'

type SearchScope = 'home' | 'tasks' | 'posts'

const route = useRoute()
const router = useRouter()
const query = ref('')
const section = computed<SearchScope>(() => {
  if (route.name === 'tasks' || route.name === 'my-tasks') return 'tasks'
  if (route.name === 'posts' || route.name === 'marked-posts' || route.name === 'replied-posts' || route.name === 'my-posts') return 'posts'
  return 'home'
})
const destination = computed(() => {
  if (route.name === 'my-tasks' || route.name === 'marked-posts' || route.name === 'replied-posts' || route.name === 'my-posts') {
    return route.name
  }
  return section.value
})

const placeholder = computed(() => {
  if (destination.value === 'tasks' || destination.value === 'my-tasks') return '搜索互助任务…'
  if (destination.value !== 'home') return '搜索校园帖子…'
  return '搜索全站任务和帖子…'
})

watch(() => route.query.q, value => { query.value = typeof value === 'string' ? value : '' }, { immediate: true })

function search(event?: KeyboardEvent) {
  if (event?.isComposing) return
  event?.preventDefault()
  const currentQuery = route.name === destination.value ? route.query : {}
  void router.push({ name: destination.value, query: { ...currentQuery, q: query.value.trim() || undefined } })
}

function clear() {
  const hasQuery = Boolean(route.query.q)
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
