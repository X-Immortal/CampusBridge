<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { X } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Schema } from '@/api/types'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import DiscoveryCard from '@/components/discovery/DiscoveryCard.vue'
import DiscoveryLead from '@/components/discovery/DiscoveryLead.vue'

const props = defineProps<{ lead?: boolean; exclude?: string[] }>()
const emit = defineEmits<{ topic: [tag: string] }>()
const route = useRoute()
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q : undefined)
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)

const feed = useInfiniteFeed<Schema<'ContentItemView'>>({
  cacheKey: () => JSON.stringify(['discovery', keyword.value, tag.value]),
  pageSize: 12,
  getKey: item => `${item.itemType}-${item.sourceId}`,
  fetchPage: (page, size) => listContent({ keyword: keyword.value, tag: tag.value, page, size })
})

watch([keyword, tag], () => { void feed.restore() }, { immediate: true })

const leadItem = computed(() => props.lead ? feed.items.value[0] : undefined)
const restItems = computed(() => {
  const items = props.lead ? feed.items.value.slice(1) : feed.items.value
  return props.exclude?.length
    ? items.filter(item => !props.exclude!.includes(`${item.itemType}-${item.sourceId}`))
    : items
})
</script>

<template>
  <div v-if="keyword || tag" class="active-filter-strip" aria-label="当前筛选">
    <router-link
      v-if="keyword"
      class="filter-token"
      :aria-label="'清除搜索 ' + keyword"
      :to="{ name: 'home', query: { ...route.query, q: undefined } }"
    >
      搜索：{{ keyword }} <X :size="13" aria-hidden="true" />
    </router-link>
    <button v-if="tag" type="button" class="filter-token" :aria-label="'移除话题 ' + tag" @click="emit('topic', tag)">
      #{{ tag }} <X :size="13" aria-hidden="true" />
    </button>
    <span v-if="feed.total.value !== undefined" class="muted tabular feed-strip-count">共 {{ feed.total.value }} 条</span>
  </div>

  <LoadState
    :loading="feed.loading.value"
    :error="feed.error.value"
    :empty="feed.empty.value"
    empty-text="没有找到相关动态，换个话题或关键词看看"
    @retry="feed.reload"
  >
    <DiscoveryLead v-if="leadItem" :item="leadItem" class="feed-lead" />

    <slot name="after-lead" />

    <div class="feed-grid">
      <DiscoveryCard
        v-for="item in restItems"
        :key="`${item.itemType}-${item.sourceId}`"
        :item="item"
        :active-tag="tag"
        @topic="emit('topic', $event)"
      />
    </div>

    <InfiniteFeedFooter
      :count="feed.items.value.length"
      :total="feed.total.value"
      :has-more="feed.hasMore.value"
      :loading="feed.loading.value"
      :loading-more="feed.loadingMore.value"
      :error="feed.loadMoreError.value"
      item-label="条动态"
      @load-more="feed.loadMore"
    />
  </LoadState>
</template>

<style scoped>
.active-filter-strip {
  padding-bottom: 4px;
}

.feed-strip-count {
  margin-left: auto;
}

.feed-lead {
  margin-bottom: 26px;
}

.feed-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 22px 20px;
}

@media (max-width: 1120px) {
  .feed-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 700px) {
  .feed-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
