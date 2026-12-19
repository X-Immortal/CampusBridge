<script setup lang="ts">
import { computed } from 'vue'
import { ChevronDown, ChevronRight, ChevronUp } from '@lucide/vue'
import type { Result, Schema } from '@/api/types'
import { relatedPeople } from '@/composables/discovery'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import PersonResult from './PersonResult.vue'
import RecentPublications from './RecentPublications.vue'

const props = defineProps<{ results: Result<'searchUsers'>; preview?: boolean; emptyFeed?: boolean }>()
const emit = defineEmits<{ follow: [person: Schema<'UserSearchView'>] }>()
const search = useDiscoverySearch()
const expanded = computed(() => search.expandedKeyword === search.keyword)
const people = computed(() => props.results.items ?? [])
const shown = computed(() => props.preview ? relatedPeople(people.value, expanded.value) : people.value)
const remaining = computed(() => Math.min(people.value.length, 5) - 2)
const match = computed(() => {
  const first = people.value[0]
  return props.preview && props.emptyFeed && props.results.total === 1 &&
    first?.nickname?.toLowerCase() === search.keyword.toLowerCase() ? first.userId : undefined
})
</script>

<template>
  <section class="people" aria-label="匹配的同学">
    <PersonResult v-for="person in shown" :key="person.userId" :person="person" :featured="!!match" @follow="emit('follow', $event)" />
    <div v-if="preview && remaining > 0" class="more">
      <button type="button" :aria-expanded="expanded" @click="search.expandedKeyword = expanded ? '' : search.keyword">
        {{ expanded ? '收起' : '再看 ' + remaining + ' 位同学' }}
        <ChevronUp v-if="expanded" :size="15" /><ChevronDown v-else :size="15" />
      </button>
      <button v-if="expanded && (results.total ?? 0) > shown.length" type="button" @click="search.chooseView('people')">
        全部 {{ results.total }} 位 <ChevronRight :size="15" />
      </button>
    </div>
    <RecentPublications v-if="match" :user-id="match" />
  </section>
</template>

<style scoped>
.people { margin-inline: var(--feed-inset); }
.more, .more button { display: flex; justify-content: center; align-items: center; }
.more { gap: 20px; border-bottom: 1px solid var(--color-border-soft); }
.more button {
  gap: 5px;
  padding: 10px;
  background: transparent;
  border: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
}
.more button:hover { color: var(--color-brand); }
</style>
