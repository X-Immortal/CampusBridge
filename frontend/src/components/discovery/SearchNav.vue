<script setup lang="ts">
import { computed, onUnmounted, ref, useTemplateRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { SlidersHorizontal } from '@lucide/vue'
import type { Query, Schema } from '@/api/types'
import { getRecommendedTags } from '@/api/community'
import { contentSorts } from '@/constants/community'
import { discoveryQuery, selectFilter, taskFilters } from '@/composables/discovery'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import { useSessionStore } from '@/stores/session'

const props = defineProps<{ filters: Query<'listContent'>; items: Schema<'ContentItemView'>[] }>()
const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const search = useDiscoverySearch()
const panel = useTemplateRef('panel')
const views = computed(() => [
  { view: 'latest', label: '综合' },
  { view: 'tasks', label: '任务' },
  { view: 'posts', label: '帖子' },
  ...(session.identity ? [{ view: 'people' as const, label: '同学' }] : [])
] as const)
const tasks = computed(() => search.view === 'tasks')
const activeCount = computed(() => tasks.value
  ? taskFilters.filter(filter => props.filters[filter.key]).length + Number(props.filters.sortBy === 'CREATED_AT')
  : Number(!!props.filters.tag))
const recommended = ref<string[]>([])
const topics = computed(() => {
  const available = props.items.flatMap(item => item.tags ?? [])
  return [...new Set([props.filters.tag, ...available, ...recommended.value].filter(Boolean))].slice(0, 12)
})
watch(() => search.view, async view => {
  if (view === 'posts' && !recommended.value.length) {
    recommended.value = await getRecommendedTags().catch(() => [])
  }
}, { immediate: true })

function closeOnEscape(event: KeyboardEvent) {
  if (event.key === 'Escape') panel.value?.hide()
}

function listenForEscape() {
  document.addEventListener('keydown', closeOnEscape)
}

function stopListening() {
  document.removeEventListener('keydown', closeOnEscape)
}
onUnmounted(stopListening)

function toggleScope() {
  const query = discoveryQuery(route.query, search.view)
  void router.push({ query: { ...query, scope: props.filters.followingOnly ? undefined : 'following' } })
}

function choose(key: typeof taskFilters[number]['key'] | 'sort' | 'tag', value?: string) {
  void router.replace({ query: selectFilter(route.query, key, value) })
}

function reset() {
  void router.replace({ query: { q: search.keyword, view: search.view, scope: route.query.scope } })
}
</script>

<template>
  <nav class="search-nav" aria-label="搜索分类与筛选">
    <button v-for="{ view, label } in views" :key="view" type="button" class="search-tab"
      :aria-pressed="search.view === view" @click="search.chooseView(view)">{{ label }}</button>
    <div v-if="search.view !== 'people'" class="tools">
      <button v-if="session.identity" type="button" role="switch" class="scope"
        :aria-checked="!!filters.followingOnly" @click="toggleScope">
        只看关注 <span aria-hidden="true" />
      </button>
      <el-popover v-if="tasks || (search.view === 'posts' && topics.length)" ref="panel" trigger="click"
        @before-enter="listenForEscape" @before-leave="stopListening"
        placement="bottom-end" width="min(360px, calc(100vw - 24px))" :show-arrow="false">
        <template #reference>
          <button type="button" class="filter" :class="{ 'is-active': activeCount }" :aria-label="tasks ? '筛选' : '话题'">
            <SlidersHorizontal :size="16" />
            <span>{{ tasks ? '筛选' : '话题' }}</span>
            <b v-if="activeCount">{{ activeCount }}</b>
          </button>
        </template>
        <div class="options">
          <div class="choices">
            <template v-if="tasks">
              <div role="group" aria-label="排序">
                <strong>排序</strong>
                <button v-for="(label, key) in contentSorts" :key="key" class="filter-chip" type="button"
                  :aria-pressed="filters.sortBy === key" :class="{ 'is-active': filters.sortBy === key }"
                  @click="choose('sort', key === 'DEADLINE' ? undefined : key)">{{ label }}</button>
              </div>
              <div v-for="{ key, name, choices } in taskFilters" :key="key" role="group" :aria-label="name">
                <strong>{{ name }}</strong>
                <button v-for="[value, label] in [['', '不限'], ...choices]" :key="value" class="filter-chip" type="button"
                  :aria-pressed="(filters[key] ?? '') === value" :class="{ 'is-active': (filters[key] ?? '') === value }"
                  @click="choose(key, value || undefined)">{{ label }}</button>
              </div>
            </template>
            <div v-else role="group" aria-label="话题">
              <button v-for="topic in topics" :key="topic" class="filter-chip" type="button"
                :aria-pressed="filters.tag === topic" :class="{ 'is-active': filters.tag === topic }"
                @click="choose('tag', topic)">#{{ topic }}</button>
            </div>
          </div>
          <footer>
            <el-button text :disabled="!activeCount" @click="reset">重置</el-button>
            <el-button type="primary" @click="panel?.hide()">完成</el-button>
          </footer>
        </div>
      </el-popover>
    </div>
  </nav>
</template>

<style scoped>
.search-nav, .tools, .tools button { display: flex; align-items: center; }
.search-nav {
  gap: 28px;
  padding-inline: var(--search-gutter);
  border-bottom: 1px solid var(--color-border-soft);
  white-space: nowrap;
}
.search-nav button {
  padding: 0;
  border: none;
  background: transparent;
  color: var(--color-text-secondary);
}
.search-tab { position: relative; height: 56px; font-size: var(--font-size-base); }
.search-nav .search-tab[aria-pressed="true"] { color: var(--color-brand); font-weight: 700; }
.search-tab[aria-pressed="true"]::after {
  content: '';
  position: absolute;
  inset: auto 0 -1px;
  height: 2px;
  background: currentColor;
}
.tools { margin-left: auto; gap: 18px; }
.tools button { gap: 6px; min-height: 38px; font-size: var(--font-size-sm); }
.search-nav button:hover, .tools .is-active, .tools [aria-checked="true"] { color: var(--color-brand); }
.scope span { background: var(--color-text-muted); border-radius: 12px; padding: 2px; width: 30px; }
.scope span::after {
  content: '';
  display: block;
  background: white;
  width: 12px;
  height: 12px;
  border-radius: 50%;
  transition: transform var(--transition-fast);
}
.scope[aria-checked="true"] span { background: var(--color-brand); }
.scope[aria-checked="true"] span::after { transform: translateX(14px); }
.options {
  display: flex;
  flex-direction: column;
  max-height: min(480px, 100dvh - var(--header-offset, 60px) - 108px);
}
.choices { padding: 4px; overflow-y: auto; overscroll-behavior: contain; }
.choices > div { display: flex; gap: 6px; flex-wrap: wrap; align-items: center; }
.choices > div + div { margin-top: 14px; }
.options strong { flex-basis: 100%; color: var(--color-text); font-size: var(--font-size-sm); }
.options .filter-chip { white-space: normal; overflow-wrap: anywhere; }
.options footer {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
  padding: 8px 4px 0;
  border-top: 1px solid var(--color-divider);
}
@media (max-height: 480px) and (min-width: 390px) {
  .options strong { flex-basis: 36px; }
  .choices > div + div { margin-top: 6px; }
  .options footer { margin-top: 4px; padding-top: 4px; }
}
@media (max-width: 600px) {
  .search-nav { gap: 14px; }
  .search-tab { height: 48px; font-size: var(--font-size-sm); }
  .tools { gap: 10px; }
  .tools button { font-size: var(--font-size-xs); gap: 4px; }
  .filter span { display: none; }
  .tools .filter { min-width: 28px; justify-content: center; }
}
@media (max-width: 385px) {
  .search-nav { gap: 9px; padding-inline: 12px; }
  .tools { gap: 6px; }
}
</style>
