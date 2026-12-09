<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Check, ChevronDown, Search, X } from '@lucide/vue'

type SearchScope = 'home' | 'tasks' | 'posts'

const scopeOptions: { value: SearchScope; label: string }[] = [
  { value: 'home', label: '全站' },
  { value: 'tasks', label: '任务' },
  { value: 'posts', label: '帖子' }
]

const route = useRoute()
const router = useRouter()
const query = ref('')
const section = computed<SearchScope>(() => {
  if (route.name === 'tasks' || route.name === 'my-tasks') return 'tasks'
  if (route.name === 'posts' || route.name === 'marked-posts' || route.name === 'replied-posts' || route.name === 'my-posts') return 'posts'
  return 'home'
})
const scope = ref<SearchScope>('home')
const scopeLabel = computed(() => scopeOptions.find(item => item.value === scope.value)?.label ?? '全站')
const destination = computed(() => {
  if (
    scope.value === section.value
    && (route.name === 'my-tasks' || route.name === 'marked-posts' || route.name === 'replied-posts' || route.name === 'my-posts')
  ) {
    return route.name
  }
  return scope.value
})
watch(section, current => { scope.value = current }, { immediate: true })

const placeholder = computed(() => {
  if (destination.value === 'tasks' || destination.value === 'my-tasks') return '搜索互助任务…'
  if (destination.value !== 'home') return '搜索校园帖子…'
  return '搜索全站任务和帖子…'
})

watch(() => route.query.q, value => { query.value = typeof value === 'string' ? value : '' }, { immediate: true })

function selectScope(next: SearchScope) {
  scope.value = next
}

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
    <el-dropdown trigger="click" placement="bottom-start" @command="selectScope">
      <button type="button" class="global-search__scope" aria-label="切换搜索范围">
        <span>{{ scopeLabel }}</span>
        <ChevronDown :size="13" aria-hidden="true" />
      </button>
      <template #dropdown>
        <el-dropdown-menu>
          <el-dropdown-item
            v-for="item in scopeOptions"
            :key="item.value"
            :command="item.value"
          >
            <span class="scope-menu-item" :class="{ 'is-active': scope === item.value }">
              <span>{{ item.label }}</span>
              <Check v-if="scope === item.value" :size="13" aria-hidden="true" />
            </span>
          </el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>

    <span class="global-search__sep" aria-hidden="true" />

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
  padding: 0 4px 0 3px;
  border: 1px solid var(--control-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.global-search:focus-within {
  border-color: var(--color-brand);
  box-shadow: 0 0 0 2px var(--color-brand-glow);
}

.global-search__scope {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 8px 0 10px;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  font-weight: 600;
  white-space: nowrap;
  outline: none;
  transition: background-color var(--transition-fast), color var(--transition-fast);
}

.global-search__scope:hover {
  background: var(--color-surface-hover);
  color: var(--color-text);
}

.global-search__scope:focus-visible {
  outline: none;
  color: var(--color-brand);
}

.global-search__sep {
  width: 1px;
  height: 16px;
  margin-inline: 2px 8px;
  background: var(--color-border);
  flex-shrink: 0;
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

.scope-menu-item {
  display: inline-flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  min-width: 68px;
}

.scope-menu-item.is-active {
  color: var(--color-brand);
  font-weight: 600;
}
</style>
