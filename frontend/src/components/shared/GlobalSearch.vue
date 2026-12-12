<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search, X } from '@lucide/vue'

import { discoveryQuery, feedView, followingOnly } from '@/composables/discovery'

const route = useRoute()
const router = useRouter()
const query = ref('')
const current = computed(() => route.name === 'home' ? route.query : {})
const view = computed(() => feedView(current.value))
const placeholder = computed(() => {
  if (view.value === 'people') return '按昵称找人'
  const scope = followingOnly(current.value) ? '关注的人 · ' : ''
  if (view.value === 'tasks') return scope + '搜任务或地点'
  if (view.value === 'posts') return scope + '搜帖子'
  return scope + '搜任务和帖子'
})
watch(() => route.fullPath, () => {
  const raw = current.value.q
  query.value = typeof raw === 'string' ? raw : ''
}, { immediate: true })

function search() {
  const base = discoveryQuery(current.value, view.value)
  void router.push({ name: 'home', query: { ...base, q: query.value.trim() || undefined } })
}

function clear() {
  query.value = ''
  if (current.value.q) search()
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
