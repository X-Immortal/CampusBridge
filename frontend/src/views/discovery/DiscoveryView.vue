<script setup lang="ts">
import { computed, useTemplateRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import banner from '@/assets/illustrations/campus-banner.svg'
import { searchUsers } from '@/api/account'
import type { Result } from '@/api/types'
import { contentFilters, discoveryQuery } from '@/composables/discovery'
import { useRequest } from '@/composables/useRequest'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import { useSessionStore } from '@/stores/session'
import ContentFeed from '@/components/discovery/ContentFeed.vue'
import DiscoveryNav from '@/components/discovery/DiscoveryNav.vue'
import DiscoveryRail from '@/components/discovery/DiscoveryRail.vue'
import PeopleResults from '@/components/discovery/PeopleResults.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const search = useDiscoverySearch()
const feed = useTemplateRef('feed')
const filters = computed(() => contentFilters(route.query))
const mixed = computed(() => search.view === 'latest' && !filters.value.followingOnly)
const page = computed({
  get: () => search.view === 'people' ? Math.max(1, Math.floor(Number(route.query.page) || 1)) : 1,
  set: value => { void router.replace({ query: { ...route.query, page: value } }) }
})
const { data: people, loading, error, load } = useRequest<Result<'searchUsers'>>()
const hasPeople = computed(() => !!(mixed.value && search.keyword && session.identity && people.value?.items?.length))

function reloadPeople() {
  const keyword = search.keyword
  const number = page.value
  people.value = undefined
  if (keyword && session.identity) void load(() => searchUsers({ keyword, page: number, size: 12 }))
}
watch([() => search.keyword, page, () => session.identity?.id], reloadPeople, { immediate: true })

function toggleTopic(topic: string) {
  const tag = topic === route.query.tag ? undefined : topic
  void router.push({ name: 'home', query: { ...discoveryQuery(route.query, 'posts'), tag } })
}
</script>

<template>
  <section class="discovery-page focus-shell">
    <DiscoveryNav :people-count="people?.total" @topic="toggleTopic" />
    <div class="focus-main">
      <header v-if="mixed && !search.keyword" class="discovery-hero">
        <img :src="banner" alt="" width="1000" height="206" />
        <h1>校园动态</h1>
      </header>

      <template v-if="search.view === 'people'">
        <router-link v-if="!session.identity" class="action-link" :to="{ name: 'login', query: { redirect: route.fullPath } }">
          登录后按昵称找同学
        </router-link>
        <LoadState v-else :loading="loading" :error="error" :empty="!people?.total"
          :empty-text="'没找到昵称含「' + search.keyword + '」的同学'" @retry="reloadPeople">
          <template #empty>
            <router-link class="action-link" :to="{ name: 'home', query: { q: search.keyword } }">查看相关内容</router-link>
          </template>
          <PeopleResults v-if="people" :results="people" :has-content="false" />
          <PagePagination v-model="page" :size="people?.size" :total="people?.total" />
        </LoadState>
      </template>
      <template v-else>
        <PeopleResults v-if="hasPeople && people" :results="people" :has-content="!feed?.empty" />
        <ContentFeed ref="feed" :filters="filters" :has-people="hasPeople" @topic="toggleTopic">
          <template #empty>
            <router-link v-if="session.identity && search.keyword && people?.total" class="action-link"
              :to="{ name: 'home', query: { q: search.keyword, view: 'people' } }">查看 {{ people.total }} 位同学</router-link>
          </template>
        </ContentFeed>
      </template>
    </div>
    <DiscoveryRail v-if="!filters.followingOnly || session.identity" :filters="filters" :items="feed?.items ?? []" />
  </section>
</template>

<style scoped>
.discovery-page { --feed-inset: 20px; }
.focus-main { overflow-wrap: anywhere; }
.focus-main :deep(.el-pagination) { flex-wrap: wrap; row-gap: 6px; }
.discovery-hero {
  position: relative;
  margin: 0 var(--feed-inset) 10px;
  border-radius: var(--radius-card);
  overflow: hidden;
  container-type: inline-size;
}
.discovery-hero img { display: block; width: 100%; height: auto; }
.discovery-hero h1 {
  position: absolute;
  left: 5.8%;
  top: 46%;
  translate: 0 -50%;
  margin: 0;
  font-size: clamp(16px, 4.55cqw, 30px);
  line-height: 1.3;
  letter-spacing: 0.045em;
  color: #4d2a5e;
}
@media (max-width: 700px) {
  .discovery-page { --feed-inset: 4px; }
}
</style>
