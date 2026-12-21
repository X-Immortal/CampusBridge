<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { computed, watch } from 'vue'
import { getRecommendations, listContent } from '@/api/discovery'
import { useRequest } from '@/composables/useRequest'

const props = defineProps<{ exclude?: number[]; limit?: number; tag?: string; following?: boolean }>()
const { data, load } = useRequest<{ id?: number; title?: string }[]>()

watch([() => props.tag, () => props.following], ([tag, followingOnly]) => {
  data.value = undefined
  void load(async () => {
    if (tag || followingOnly) {
      const page = await listContent({ itemTypes: ['POST'], tag, followingOnly, size: 9 })
      return (page.items ?? []).map(item => ({ id: item.sourceId, title: item.title }))
    }
    return (await getRecommendations()).hotPosts ?? []
  })
}, { immediate: true })

const posts = computed(() => data.value?.filter(item => item.id && !props.exclude?.includes(item.id)).slice(0, props.limit ?? 6))
const heading = computed(() => props.tag || props.following ? '更多帖子' : '推荐帖子')
</script>

<template>
  <section v-if="posts?.length" class="paper-surface ranking" :aria-label="heading">
    <h2>{{ heading }}</h2>
    <ul>
      <li v-for="post in posts" :key="post.id">
        <BrowseLink :to="{ name: 'post-detail', params: { postId: post.id } }">{{ post.title }}</BrowseLink>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.ranking { padding: 14px 16px 8px; }
h2 { margin: 0; font-size: var(--font-size-base); }
ul { list-style: none; padding: 0; margin: 8px 0 0; }
li { padding: 11px 0; }
li + li { border-top: 1px solid var(--color-border-soft); }
a {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
  font-size: var(--font-size-sm);
  line-height: 1.6;
}
a:hover { color: var(--color-brand); }
</style>
