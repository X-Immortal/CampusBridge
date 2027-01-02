<script setup lang="ts">
import { computed, provide, useTemplateRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import banner from '@/assets/illustrations/campus-banner.svg'
import { contentFilters, discoveryQuery } from '@/composables/discovery'
import { discoveryFollowsKey, useDiscoveryFollows } from '@/composables/useDiscoveryFollows'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import { useSessionStore } from '@/stores/session'
import ContentFeed from '@/components/discovery/ContentFeed.vue'
import DiscoveryNav from '@/components/discovery/DiscoveryNav.vue'
import DiscoveryRail from '@/components/discovery/DiscoveryRail.vue'
import SearchResults from '@/components/discovery/SearchResults.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const search = useDiscoverySearch()
const feed = useTemplateRef('feed')
const filters = computed(() => contentFilters(route.query))
const mixed = computed(() => search.view === 'latest' && !filters.value.followingOnly)
provide(discoveryFollowsKey, useDiscoveryFollows())

function toggleTopic(topic: string) {
  const tag = topic === route.query.tag ? undefined : topic
  void router.push({ name: 'discovery', query: { ...discoveryQuery(route.query, 'posts'), tag } })
}
</script>

<template>
  <SearchResults v-if="search.keyword" :filters="filters" @topic="toggleTopic" />
  <section v-else class="discovery-page focus-shell">
    <DiscoveryNav :filters="filters" @topic="toggleTopic" />
    <div class="focus-main">
      <header v-if="mixed" class="discovery-hero">
        <img :src="banner" alt="" width="1000" height="206" />
        <h1>校园动态</h1>
      </header>
      <ContentFeed ref="feed" :filters="filters" @topic="toggleTopic" />
    </div>
    <DiscoveryRail v-if="!filters.followingOnly || session.identity" :filters="filters" :items="feed?.items ?? []" />
  </section>
</template>

<style scoped>
.discovery-page { --feed-inset: 20px; }
.focus-main { overflow-wrap: anywhere; }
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
