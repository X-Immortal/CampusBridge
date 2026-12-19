<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, useTemplateRef } from 'vue'
import type { Query, Schema } from '@/api/types'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import RecentSearches from './RecentSearches.vue'
import TaskSuggestions from './TaskSuggestions.vue'
import RecommendationsPanel from './RecommendationsPanel.vue'

const props = defineProps<{ filters: Query<'listContent'>; items: Schema<'ContentItemView'>[] }>()
const search = useDiscoverySearch()
const desktop = window.matchMedia('(min-width: 1181px)')
const wide = ref(desktop.matches)
const first = useTemplateRef('first')
const last = useTemplateRef('last')
const tall = ref(false)
const pinnedHeight = ref(0)
const topItems = computed(() => props.items.slice(0, 3))
const excludeTasks = computed(() => topItems.value.flatMap(item => item.itemType === 'TASK' && item.sourceId ? [item.sourceId] : []))
const excludePosts = computed(() => topItems.value.flatMap(item => item.itemType === 'POST' && item.sourceId ? [item.sourceId] : []))

function measure() {
  wide.value = desktop.matches
  const a = first.value?.offsetHeight ?? 0
  const b = last.value?.offsetHeight ?? 0
  const height = a && b ? a + b + 12 : a + b
  const header = parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--header-offset')) || 60
  tall.value = !!(a && b && height > window.innerHeight - header - 52)
  pinnedHeight.value = tall.value ? b : height
}

const observer = new ResizeObserver(measure)
onMounted(() => {
  if (first.value) observer.observe(first.value)
  if (last.value) observer.observe(last.value)
  window.addEventListener('resize', measure)
})
onUnmounted(() => {
  observer.disconnect()
  window.removeEventListener('resize', measure)
})
</script>

<template>
  <aside class="discovery-rail" :class="{ 'discovery-rail--tall': tall }" :style="{ '--pinned-height': pinnedHeight + 'px' }"
    :aria-label="search.keyword ? '搜索记录' : '相关内容'">
    <div ref="first">
      <RecentSearches v-if="wide && search.keyword" />
      <TaskSuggestions v-else-if="wide && search.view !== 'posts'" :filters="filters"
        :mixed="search.view === 'latest'" :exclude="excludeTasks" />
    </div>
    <div ref="last">
      <RecommendationsPanel v-if="wide && !search.keyword && search.view !== 'tasks'" :exclude="excludePosts"
        :tag="filters.tag" :following="filters.followingOnly" :limit="search.view === 'latest' ? 3 : 6" />
    </div>
  </aside>
</template>

<style scoped>
.discovery-rail {
  display: flex;
  flex-direction: column;
  min-width: 0;
  gap: 12px;
}
.discovery-rail > div:empty { display: none; }
.discovery-rail:not(.discovery-rail--tall), .discovery-rail--tall > div:last-child {
  position: sticky;
  top: min(calc(var(--header-offset, 60px) + 20px), calc(100dvh - var(--pinned-height) - 16px));
}
.discovery-rail--tall { align-self: stretch; }
@media (max-width: 1180px) {
  .discovery-rail { display: none; }
}
</style>
