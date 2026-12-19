<script setup lang="ts">
import { computed } from 'vue'
import { History } from '@lucide/vue'
import { useDiscoverySearch } from '@/stores/discoverySearch'

const props = defineProps<{ compact?: boolean }>()
const emit = defineEmits<{ select: [] }>()
const search = useDiscoverySearch()
const words = computed(() => search.recent.filter(word => props.compact || word !== search.keyword))

function select(word: string) {
  emit('select')
  search.submit(search.view === 'people' ? 'latest' : search.view, word)
}
</script>

<template>
  <section v-if="words.length" class="recent" :class="compact ? 'recent--compact' : 'paper-surface'">
    <header>
      <h2>最近搜索</h2>
      <button type="button" @click="search.recent = []">清空</button>
    </header>
    <div class="recent__words">
      <button v-for="word in words" :key="word" type="button" data-search-option @click="select(word)">
        <History v-if="!compact" :size="14" aria-hidden="true" /><span>{{ word }}</span>
      </button>
    </div>
  </section>
</template>

<style scoped>
.recent { padding: 14px 16px; min-width: 0; }
header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
h2 { margin: 0; font-size: var(--font-size-base); }
button {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  border: 0;
  border-radius: var(--radius-control);
  background: transparent;
  text-align: left;
  padding: 7px 4px;
  overflow-wrap: anywhere;
}
button:hover { color: var(--color-brand); background: var(--color-surface-hover); }
header button { color: var(--color-text-muted); font-size: var(--font-size-xs); padding-block: 0; }
.recent__words { display: grid; gap: 4px; }
.recent__words button { min-width: 0; }
.recent__words span { overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.recent--compact { padding: 8px; }
.recent--compact h2 { font-size: var(--font-size-sm); }
.recent--compact .recent__words { display: flex; flex-wrap: wrap; gap: 6px; }
.recent--compact .recent__words button { border: 1px solid var(--color-border); border-radius: var(--radius-chip); padding: 4px 10px; }
svg { flex: none; }
</style>
