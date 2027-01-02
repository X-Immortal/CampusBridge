<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Search, Users, X } from '@lucide/vue'
import { followingOnly, type FeedView } from '@/composables/discovery'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import { useSessionStore } from '@/stores/session'
import RecentSearches from '@/components/discovery/RecentSearches.vue'

const route = useRoute()
const session = useSessionStore()
const search = useDiscoverySearch()
const input = ref<HTMLInputElement>()
const menu = ref<HTMLElement>()
const open = ref(false)
const keyword = computed(() => search.text.trim())
const visible = computed(() => open.value && (keyword.value ? !!session.identity : search.recent.length > 0))
const scope = computed(() => route.name === 'discovery' && followingOnly(route.query) ? '关注的人 · ' : '')
const contentLabel = computed(() => {
  if (search.view === 'tasks') return '搜任务'
  if (search.view === 'posts') return '搜帖子'
  return '搜全部内容'
})
const placeholder = computed(() => {
  if (search.view === 'people') return '按昵称找同学'
  if (search.view === 'tasks') return scope.value + '搜任务或地点'
  if (search.view === 'posts') return scope.value + '搜帖子'
  return scope.value + (session.identity && !scope.value ? '搜任务、帖子或同学' : '搜任务和帖子')
})

watch(() => route.fullPath, () => { open.value = false })

function submit(view: FeedView = search.view) {
  open.value = false
  input.value?.blur()
  search.submit(view)
}

function blur(event: FocusEvent) {
  if (!(event.currentTarget as HTMLElement).contains(event.relatedTarget as Node | null)) open.value = false
}

function navigate(event: KeyboardEvent) {
  if (event.isComposing) return
  if (event.key === 'Escape') {
    event.preventDefault()
    event.stopPropagation()
    input.value?.focus()
    open.value = false
    return
  }
  if (!menu.value || (event.key !== 'ArrowDown' && event.key !== 'ArrowUp')) return
  const options = Array.from(menu.value.querySelectorAll<HTMLButtonElement>('[data-search-option]'))
  const current = options.findIndex(option => option === event.target)
  event.preventDefault()
  const next = event.key === 'ArrowDown' ? current + 1 : current - 1
  if (next < 0) input.value?.focus()
  else options[next]?.focus()
}
</script>

<template>
  <form class="global-search" role="search" @submit.prevent="submit()" @focusout="blur" @keydown="navigate">
    <input
      ref="input"
      v-model="search.text"
      type="search"
      class="global-search__input"
      autocomplete="off"
      maxlength="200"
      :placeholder="placeholder"
      :aria-label="placeholder"
      enterkeyhint="search"
      @focus="open = true"
      @click="open = true"
      @input="open = true"
    />
    <button v-if="search.text || search.keyword" type="button" class="global-search__icon-btn" aria-label="清除搜索" @click="open = false; search.leave()">
      <X :size="15" aria-hidden="true" />
    </button>
    <button type="submit" class="global-search__icon-btn" aria-label="执行搜索">
      <Search :size="16" aria-hidden="true" />
    </button>
    <div v-if="visible" ref="menu" class="global-search__menu" @mousedown.prevent>
      <template v-if="keyword">
        <button type="button" data-search-option :aria-pressed="search.view !== 'people'" @click="submit(search.view === 'people' ? 'latest' : search.view)">
          <Search :size="15" />{{ scope + contentLabel }}「{{ keyword }}」
        </button>
        <button type="button" data-search-option :aria-pressed="search.view === 'people'" @click="submit('people')">
          <Users :size="15" />按昵称找「{{ keyword }}」
        </button>
      </template>
      <RecentSearches v-else @select="open = false" />
    </div>
  </form>
</template>

<style scoped>
.global-search {
  position: relative;
  display: flex;
  align-items: center;
  width: 100%;
  min-width: 0;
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

.global-search__input::placeholder { color: var(--color-text-placeholder); text-overflow: ellipsis; }
.global-search__input::-webkit-search-cancel-button { display: none; }

.global-search__icon-btn {
  flex: 0 0 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-muted);
}

.global-search__menu {
  position: absolute;
  top: calc(100% + 6px);
  left: 0;
  width: 100%;
  min-width: min(250px, 65vw);
  max-height: 55dvh;
  overflow-y: auto;
  padding: 6px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  box-shadow: var(--sheet-shadow);
}

.global-search__menu button {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 9px;
  text-align: left;
  overflow-wrap: anywhere;
  font-size: var(--font-size-sm);
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-secondary);
  border: 0;
}

.global-search__menu svg { flex-shrink: 0; }
.global-search__menu button[aria-pressed='true'] { color: var(--color-brand); background: var(--color-brand-soft); }
.global-search__icon-btn:hover, .global-search__menu button:hover {
  color: var(--color-brand);
  background: var(--color-surface-hover);
}
@media (max-width: 380px) {
  .global-search__input:placeholder-shown ~ button[type='submit'] { display: none; }
  .global-search__input::placeholder { font-size: var(--font-size-xs); }
}
</style>
