<script setup lang="ts">
import { computed, useTemplateRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { searchUsers } from '@/api/account'
import type { Query, Result, Schema } from '@/api/types'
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
const router = useRouter()
const session = useSessionStore()
const search = useDiscoverySearch()
const feed = useTemplateRef('feed')
const peopleOnly = computed(() => search.view === 'people')
const page = computed({
  get: () => peopleOnly.value ? Math.max(1, Math.floor(Number(route.query.page) || 1)) : 1,
  set: value => { void router.replace({ query: { ...route.query, page: value } }) }
})
const showPeople = computed(() => !!session.identity &&
  (peopleOnly.value || (search.view === 'latest' && !props.filters.followingOnly)))
const { data: people, loading, error, load } = useRequest<Result<'searchUsers'>>()
const showMatches = computed(() => showPeople.value && (peopleOnly.value || !!people.value?.items?.length || !!error.value))
const filtered = computed(() => props.filters.followingOnly || props.filters.tag ||
  props.filters.category || props.filters.campus || props.filters.rewardType)

function updateFollow(person: Schema<'UserSearchView'>) {
  const result = people.value
  if (!result?.items) return
  people.value = { ...result, items: result.items.map(item => item.userId === person.userId ? person : item) }
}

function reloadPeople() {
  people.value = undefined
  if (showPeople.value) void load(() => searchUsers({ keyword: search.keyword, page: page.value, size: 12 }))
}
watch([showPeople, () => search.keyword, page, () => session.identity?.id], reloadPeople, { immediate: true })
</script>

<template>
  <section class="search-results" aria-label="搜索结果">
    <SearchNav :filters="filters" :items="feed?.items ?? []" />
    <div class="results-list">
      <router-link v-if="peopleOnly && !session.identity" class="action-link"
        :to="{ name: 'login', query: { redirect: route.fullPath } }">登录后按昵称找同学</router-link>
      <LoadState v-if="showMatches" :loading="loading" :error="error" :empty="!people?.total"
        :empty-text="'没找到昵称含「' + search.keywordLabel + '」的同学'" @retry="reloadPeople">
        <template #empty>
          <router-link class="action-link" :to="{ query: { q: search.keyword } }">查看相关内容</router-link>
        </template>
        <PeopleResults v-if="people" :results="people" :preview="!peopleOnly" :empty-feed="feed?.empty" @follow="updateFollow" />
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
.search-results { --search-gutter: 30px; --feed-inset: 20px; overflow-wrap: anywhere; }
.results-list { padding: 0 calc(var(--search-gutter) - var(--feed-inset)) 18px; }
.results-list :deep(.el-pagination) { flex-wrap: wrap; row-gap: 6px; }
@media (max-width: 700px) {
  .search-results { --search-gutter: 16px; --feed-inset: 4px; }
}
</style>
