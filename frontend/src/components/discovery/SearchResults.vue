<script setup lang="ts">
import { computed, useTemplateRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { searchUsers } from '@/api/account'
import type { Query, Result } from '@/api/types'
import { usePageBounds, useQueryPage } from '@/composables/useQueryPage'
import { useRequest } from '@/composables/useRequest'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import { useSessionStore } from '@/stores/session'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import ContentFeed from './ContentFeed.vue'
import PeopleResults from './PeopleResults.vue'
import SearchNav from './SearchNav.vue'

const props = defineProps<{ filters: Query<'listContent'> }>()
const emit = defineEmits<{ topic: [tag: string] }>()
const route = useRoute()
const session = useSessionStore()
const search = useDiscoverySearch()
const feed = useTemplateRef('feed')
const peopleOnly = computed(() => search.view === 'people')
const page = useQueryPage()
const showPeople = computed(() => !!session.identity &&
  (peopleOnly.value || (search.view === 'latest' && !props.filters.followingOnly)))
const { data: people, loading, error, load, reset } = useRequest<Result<'searchUsers'>>()
const showMatches = computed(() => showPeople.value && (peopleOnly.value || !!people.value?.items?.length || !!error.value))
const filtered = computed(() => props.filters.followingOnly || props.filters.tag ||
  props.filters.category || props.filters.campus || props.filters.rewardType)

const pageSize = 12
function reloadPeople() {
  reset()
  if (showPeople.value) void load(() => searchUsers({ keyword: search.keyword, page: peopleOnly.value ? page.value : 1, size: pageSize }))
}
watch([showPeople, () => search.keyword, page, () => session.identity?.id], reloadPeople, { immediate: true })
usePageBounds(page, () => peopleOnly.value ? people.value : undefined, pageSize)
</script>

<template>
  <section class="search-results" aria-label="搜索结果">
    <SearchNav :filters="filters" :items="feed?.items ?? []" />
    <div class="results-list">
      <router-link v-if="peopleOnly && !session.identity" class="action-link"
        :to="{ name: 'login', query: { redirect: route.fullPath } }">登录后按昵称找同学</router-link>
      <LoadState skeleton="people" v-if="showMatches" :loading="loading" :error="error" :empty="!people?.total" illustration="boat"
        :empty-text="'没找到昵称里有「' + search.keywordLabel + '」的同学'" @retry="reloadPeople">
        <template #empty>
          <router-link class="action-link" :to="{ query: { q: search.keyword } }">查看相关内容</router-link>
        </template>
        <PeopleResults v-if="people" :results="people" :preview="!peopleOnly" :empty-feed="feed?.empty" />
        <PagePagination v-if="peopleOnly" v-model="page" :size="people?.size" :total="people?.total" />
      </LoadState>
      <ContentFeed v-if="!peopleOnly" ref="feed" :filters="filters"
        :has-people="showMatches || (showPeople && loading)" @topic="emit('topic', $event)">
        <template #empty>
          <router-link v-if="filtered" class="action-link" :to="{ query: { q: search.keyword, view: route.query.view } }">
            清除筛选
          </router-link>
          <router-link v-else-if="search.view !== 'latest'" class="action-link" :to="{ query: { q: search.keyword } }">
            查看全部结果
          </router-link>
        </template>
      </ContentFeed>
    </div>
  </section>
</template>

<style scoped>
.search-results {
  --search-gutter: 30px;
  --feed-inset: 20px;
  display: grid;
  grid-template-rows: auto 1fr;
  overflow-wrap: anywhere;
}
.results-list { padding: 0 calc(var(--search-gutter) - var(--feed-inset)) 18px; }
.results-list:has(> .load-empty) {
  display: grid;
  align-items: center;
  padding-bottom: min(14dvh, 120px);
}
.results-list :deep(.el-pagination) { flex-wrap: wrap; row-gap: 6px; }
@media (max-width: 700px) {
  .search-results { --search-gutter: 16px; --feed-inset: 4px; }
}
</style>
