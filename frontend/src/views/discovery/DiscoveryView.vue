<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ContentFeed from '@/components/discovery/ContentFeed.vue'

const route = useRoute()
const router = useRouter()
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)

function toggleTopic(next?: string) {
  void router.push({ name: 'home', query: { ...route.query, tag: next === tag.value ? undefined : next } })
}
</script>

<template>
  <section class="browse-page">
    <h1 class="sr-only">发现</h1>

    <div class="discovery-shell">
      <ContentFeed @topic="toggleTopic" />
    </div>
  </section>
</template>

<style scoped>
/* 发现页是全站唯一按时间排的页面，单列时间线，不带左右栏 */
.discovery-shell {
  width: min(100%, 840px);
  margin-inline: auto;
  min-width: 0;
}
</style>
