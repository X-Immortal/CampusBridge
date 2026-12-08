<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search, X } from '@lucide/vue'

const route = useRoute()
const router = useRouter()
const query = ref('')
type SearchScope = 'home' | 'tasks' | 'posts'
const section = computed<SearchScope>(() => {
  if (route.name === 'tasks' || route.name === 'my-tasks') return 'tasks'
  if (route.name === 'posts' || route.name === 'marked-posts' || route.name === 'replied-posts') return 'posts'
  return 'home'
})
const scope = ref<SearchScope>('home')
const destination = computed(() => {
  if (scope.value === section.value && (route.name === 'my-tasks' || route.name === 'marked-posts' || route.name === 'replied-posts')) {
    return route.name
  }
  return scope.value
})
watch(section, current => { scope.value = current }, { immediate: true })
const placeholder = computed(() => {
  if (destination.value === 'tasks' || destination.value === 'my-tasks') return '搜索任务'
  if (destination.value !== 'home') return '搜索帖子'
  return '搜索全站任务和帖子'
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
    <button type="submit" aria-label="搜索"><Search :size="18" aria-hidden="true" /></button>
    <select v-model="scope" aria-label="搜索范围">
      <option value="home">全站</option>
      <option value="tasks">任务</option>
      <option value="posts">帖子</option>
    </select>
    <input v-model="query" type="search" :placeholder="placeholder" :aria-label="placeholder" enterkeyhint="search" @keydown.enter="search" />
    <button v-if="query" type="button" aria-label="清除搜索" @click="clear"><X :size="16" aria-hidden="true" /></button>
  </form>
</template>

<style scoped>
.global-search {
  display: flex;
  align-items: center;
  width: 100%;
  min-width: 0;
  max-width: 480px;
  min-height: 36px;
  padding-inline: 4px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}
:root[data-style='retro'] .global-search {
  border: 1.5px solid var(--color-border-ink);
  box-shadow: var(--shadow-xs);
}
.global-search:focus-within { border-color: var(--color-brand); box-shadow: 0 0 0 2px var(--color-brand-glow); }
:root[data-style='retro'] .global-search:focus-within { border-color: var(--color-brand); box-shadow: 2px 2px 0 var(--color-brand); }
.global-search select {
  min-inline-size: 53px;
  margin-right: 8px;
  padding-right: 3px;
  border: 0;
  border-right: 1px solid var(--color-border-soft);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}
.global-search input { width: 100%; min-width: 0; border: 0; outline: none; background: transparent; color: var(--color-text); }
.global-search input::placeholder { color: var(--color-text-muted); }
.global-search input::-webkit-search-cancel-button { display: none; }
.global-search button {
  flex: 0 0 30px;
  min-height: 34px;
  display: grid;
  place-items: center;
  border: 0;
  background: transparent;
  color: var(--color-text-secondary);
}
.global-search button:hover { color: var(--color-brand); }
</style>
