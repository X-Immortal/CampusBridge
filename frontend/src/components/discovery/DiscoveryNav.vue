<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ChevronDown, Flame, Hash, MessageSquare, PenLine, SlidersHorizontal } from '@lucide/vue'
import { getRecommendedTags } from '@/api/community'
import type { Query } from '@/api/types'
import { discoveryQuery, taskFilters } from '@/composables/discovery'
import { contentSorts } from '@/constants/community'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import { useSessionStore } from '@/stores/session'

const props = defineProps<{ filters: Query<'listContent'> }>()
const emit = defineEmits<{ topic: [tag: string] }>()
const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const search = useDiscoverySearch()
const following = computed(() => Boolean(props.filters.followingOnly))
const sort = computed({
  get: () => props.filters.sortBy,
  set: value => {
    void router.replace({ query: { ...route.query, sort: value === 'DEADLINE' ? undefined : value } })
  }
})
const topics = ref<string[]>([])
const expanded = ref(false)
const activeCount = computed(() => search.view === 'tasks'
  ? taskFilters.filter(filter => props.filters[filter.key]).length
  : Number(!!props.filters.tag))

onMounted(async () => {
  try {
    topics.value = (await getRecommendedTags()).slice(0, 8)
  } catch {
    topics.value = []
  }
})
watch(() => search.view, () => { expanded.value = false })

function scope(follow: boolean) {
  void router.push({ query: { ...discoveryQuery(route.query, search.view), scope: follow ? 'following' : undefined } })
}

function choose(key: typeof taskFilters[number]['key'], value?: string) {
  void router.replace({ query: { ...route.query, [key]: value === route.query[key] ? undefined : value } })
}
</script>

<template>
  <nav class="side-nav discovery-nav" aria-label="发现页导航">
    <div class="side-nav__section discovery-nav__views">
      <button type="button" class="side-nav__item" :aria-pressed="search.view === 'latest'" @click="search.chooseView('latest')">
        <Flame :size="15" />全部
      </button>
      <button type="button" class="side-nav__item" :aria-pressed="search.view === 'tasks'" @click="search.chooseView('tasks')">
        <PenLine :size="15" />找任务
      </button>
      <button type="button" class="side-nav__item" :aria-pressed="search.view === 'posts'" @click="search.chooseView('posts')">
        <MessageSquare :size="15" />看帖子
      </button>
    </div>
    <div class="side-nav__section discovery-nav__scope">
      <template v-if="session.identity">
        <p class="side-nav__label">内容来自</p>
        <div class="rail-chips">
          <button class="filter-chip" :class="{ 'is-active': !following }" :aria-pressed="!following" @click="scope(false)">全站</button>
          <button class="filter-chip" :class="{ 'is-active': following }" :aria-pressed="following" @click="scope(true)">关注的人</button>
        </div>
      </template>
      <label v-if="search.view === 'tasks'" class="mobile-sort">
        <select v-model="sort" aria-label="任务排序">
          <option v-for="(label, key) in contentSorts" :key="key" :value="key">{{ label }}</option>
        </select>
        <ChevronDown :size="13" aria-hidden="true" />
      </label>
      <button v-if="search.view === 'tasks' || topics.length" type="button" class="filter-chip discovery-nav__expand"
        :class="{ 'is-active': expanded || activeCount }" :aria-expanded="expanded" @click="expanded = !expanded">
        <SlidersHorizontal :size="14" />{{ search.view === 'tasks' ? '筛选' : '话题' }}
        <span v-if="activeCount">{{ activeCount }}</span>
      </button>
    </div>
    <div class="discovery-nav__filters" :class="{ 'is-expanded': expanded }">
      <template v-if="search.view === 'tasks'">
        <div class="side-nav__section desktop-sort" role="group" aria-label="任务排序">
          <p class="side-nav__label">排序</p>
          <div class="rail-chips">
            <button v-for="(label, key) in contentSorts" :key="key" type="button" class="filter-chip"
              :class="{ 'is-active': sort === key }" :aria-pressed="sort === key" @click="sort = key">{{ label }}</button>
          </div>
        </div>
        <div v-for="filter in taskFilters" :key="filter.key" class="side-nav__section" role="group" :aria-label="filter.name">
          <p class="side-nav__label">{{ filter.name }}</p>
          <div class="rail-chips">
            <button type="button" class="filter-chip" :class="{ 'is-active': !filters[filter.key] }"
              :aria-pressed="!filters[filter.key]" @click="choose(filter.key)">不限</button>
            <button v-for="[value, label] in filter.choices" :key="value" type="button" class="filter-chip"
              :class="{ 'is-active': filters[filter.key] === value }" :aria-pressed="filters[filter.key] === value"
              @click="choose(filter.key, value)">{{ label }}</button>
          </div>
        </div>
      </template>
      <div v-else-if="topics.length" class="side-nav__section topics">
        <p class="side-nav__label">热门话题</p>
        <button v-for="topic in topics" :key="topic" type="button" class="side-nav__topic"
          :aria-pressed="route.query.tag === topic" @click="emit('topic', topic)">
          <Hash :size="13" aria-hidden="true" />{{ topic }}
        </button>
      </div>
    </div>
  </nav>
</template>

<style scoped>
.discovery-nav {
  position: sticky;
  top: calc(var(--header-offset, 60px) + 20px);
  max-height: calc(100dvh - var(--header-offset, 60px) - 36px);
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: var(--color-border) transparent;
}

.discovery-nav svg { flex-shrink: 0; }
.discovery-nav__expand, .mobile-sort { display: none; }
.discovery-nav__filters { display: grid; gap: 12px; }
.rail-chips { display: flex; flex-wrap: wrap; gap: 6px; }
.side-nav__topic { overflow-wrap: anywhere; }

@media (min-width: 901px) {
  .discovery-nav__views { gap: 4px; }
  .side-nav__item { min-height: 46px; padding: 10px 12px; gap: 10px; font-size: var(--font-size-base); }
  .side-nav__item svg { width: 18px; height: 18px; }
  .side-nav__section + .side-nav__section { padding-top: 0; }
  .discovery-nav__scope:not(:has(.rail-chips)) { display: none; }
  .side-nav__label, .rail-chips { padding-inline: 12px; }
  .side-nav__label { font-size: 0.8125rem; margin-bottom: 5px; }
  .filter-chip { font-size: 0.8125rem; padding-inline: 10px; }
  .side-nav__topic { padding-inline: 12px; font-size: 0.875rem; }
}
@media (min-width: 901px) and (max-height: 760px) {
  .discovery-nav, .discovery-nav__filters { gap: 9px; }
  .side-nav__label { margin-bottom: 3px; }
  .filter-chip { padding-block: 4px; }
}

@media (max-width: 900px) {
  .discovery-nav {
    position: static;
    gap: 8px;
    max-height: none;
    overflow: visible;
  }
  .discovery-nav__views { grid-auto-flow: column; grid-auto-columns: 1fr; gap: 4px; }
  .discovery-nav .side-nav__item { justify-content: center; padding: 7px 2px; gap: 5px; white-space: nowrap; }
  .desktop-sort, .discovery-nav__scope .side-nav__label,
  .discovery-nav__filters:not(.is-expanded) { display: none; }
  .discovery-nav__scope { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; padding: 0; }
  .mobile-sort { display: inline-flex; position: relative; align-items: center; margin-left: auto; color: var(--color-brand); }
  .mobile-sort select {
    appearance: none;
    padding: 5px 24px 5px 10px;
    border: 1px solid var(--color-border);
    border-radius: var(--radius-chip);
    color: inherit;
    background: var(--color-surface);
    font-size: var(--font-size-xs);
    font-weight: 600;
  }
  .mobile-sort svg { position: absolute; right: 7px; pointer-events: none; }
  .discovery-nav__expand { display: inline-flex; margin-left: auto; }
  .mobile-sort + .discovery-nav__expand { margin-left: 0; }
  .discovery-nav__filters { gap: 7px; }
  .discovery-nav__filters .side-nav__section:not(.topics, .desktop-sort) {
    grid-template-columns: auto 1fr;
    align-items: baseline;
    gap: 8px;
    padding: 0;
  }
  .side-nav__label { padding: 0; margin: 0; }
  .topics .side-nav__label { display: none; }
  .topics { display: flex; flex-wrap: wrap; }
  .side-nav__topic { width: auto; padding: 6px 8px; }
}
@media (max-width: 360px) {
  .discovery-nav .side-nav__item { font-size: var(--font-size-xs); gap: 3px; }
  .filter-chip { padding-inline: 6px; }
  .discovery-nav__scope, .rail-chips { gap: 4px; }
  .mobile-sort select { padding-inline: 6px 20px; }
}
</style>
