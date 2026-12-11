<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { X } from '@lucide/vue'
import { listContent } from '@/api/discovery'
import type { Schema } from '@/api/types'
import { campusTimestamp } from '@/composables/presentation'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import InfiniteFeedFooter from '@/components/shared/InfiniteFeedFooter.vue'
import LoadState from '@/components/shared/LoadState.vue'
import DiscoveryRow from '@/components/discovery/DiscoveryRow.vue'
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

/* 发现页按自然日分组，日期在左侧栏位，条目时间仍由行内的相对时间承担 */
const dayStamp = new Intl.DateTimeFormat('en-CA', { year: 'numeric', month: '2-digit', day: '2-digit', timeZone: 'Asia/Shanghai' })
const monthDay = new Intl.DateTimeFormat('zh-CN', { month: 'long', day: 'numeric', timeZone: 'Asia/Shanghai' })
const weekday = new Intl.DateTimeFormat('zh-CN', { weekday: 'short', timeZone: 'Asia/Shanghai' })

const leadItem = computed(() => props.lead ? feed.items.value[0] : undefined)
const restItems = computed(() => props.lead ? feed.items.value.slice(1) : feed.items.value)

const groups = computed(() => {
  const today = dayStamp.format(Date.now())
  const yesterday = dayStamp.format(Date.now() - 86_400_000)
  const result: { key: string; label: string; weekday: string; items: Schema<'ContentItemView'>[] }[] = []
  for (const item of restItems.value) {
    if (props.exclude?.includes(`${item.itemType}-${item.sourceId}`)) continue
    const instant = campusTimestamp(item.createdAt ?? item.sortTime)
    const valid = !Number.isNaN(instant)
    const key = valid ? dayStamp.format(instant) : 'unknown'
    let group = result[result.length - 1]
    if (!group || group.key !== key) {
      group = {
        key,
        label: !valid ? '更早' : key === today ? '今天' : key === yesterday ? '昨天' : monthDay.format(instant),
        weekday: valid ? weekday.format(instant) : '',
        items: []
      }
      result.push(group)
    }
    group.items.push(item)
  }
  return result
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

    <div class="timeline">
      <section v-for="group in groups" :key="group.key" class="timeline__group" :aria-label="group.label + (group.weekday ? ' ' + group.weekday : '')">
        <h2 class="timeline__date">
          <span class="timeline__label">{{ group.label }}</span>
          <span v-if="group.weekday" class="timeline__weekday">{{ group.weekday }}</span>
        </h2>
        <div class="timeline__rows">
          <DiscoveryRow
            v-for="item in group.items"
            :key="`${item.itemType}-${item.sourceId}`"
            class="timeline__row"
            :item="item"
            :active-tag="tag"
            @topic="emit('topic', $event)"
          />
        </div>
      </section>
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

.timeline {
  display: grid;
  gap: 26px;
}

.timeline__group {
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr);
  column-gap: 20px;
}

.timeline__date {
  display: grid;
  align-content: start;
  gap: 2px;
  margin: 0;
  padding-top: 15px;
}

.timeline__label {
  font-size: var(--font-size-sm);
  font-weight: 700;
  color: var(--color-text);
}

.timeline__weekday {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.timeline__rows {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  column-gap: 26px;
  min-width: 0;
}

/* 两列并排时用行顶细线分隔，首行两条不画线 */
.timeline__row {
  border-top: 1px solid var(--list-divider);
}

.timeline__row:nth-child(-n + 2) {
  border-top-color: transparent;
}

@media (max-width: 900px) {
  .timeline__group {
    grid-template-columns: minmax(0, 1fr);
    row-gap: 2px;
  }

  .timeline__rows {
    grid-template-columns: minmax(0, 1fr);
  }

  .timeline__row:nth-child(2) {
    border-top-color: var(--list-divider);
  }

  .timeline__row:nth-child(1) {
    border-top-color: transparent;
  }

  .timeline__date {
    display: flex;
    align-items: baseline;
    gap: 8px;
    padding-top: 0;
    padding-bottom: 2px;
  }
}
</style>
