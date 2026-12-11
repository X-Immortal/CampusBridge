<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { PenLine } from '@lucide/vue'
import type { Query } from '@/api/types'
import { useQueryChoice } from '@/composables/useQueryChoice'
import { usePostTopics } from '@/composables/postTopics'
import { useSessionStore } from '@/stores/session'
import ContentFeed from '@/components/discovery/ContentFeed.vue'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'

const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const sortBy = useQueryChoice<NonNullable<Query<'listContent'>['sortBy']>>('sort', ['CREATED_AT', 'DEADLINE'], 'CREATED_AT')
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const { topics, loadTopics } = usePostTopics()
void loadTopics()

const sorts: { value: NonNullable<Query<'listContent'>['sortBy']>; label: string }[] = [
  { value: 'CREATED_AT', label: '最新动态' },
  { value: 'DEADLINE', label: '即将截止' }
]

function toggleTopic(next?: string) {
  void router.push({ name: 'home', query: { ...route.query, tag: next === tag.value ? undefined : next } })
}

function compose() {
  const target = { name: 'posts' as const, query: { new: '1' } }
  if (session.identity) void router.push(target)
  else void router.push({ name: 'login', query: { redirect: router.resolve(target).fullPath } })
}
</script>

<template>
  <section class="browse-page">
    <h1 class="sr-only">发现</h1>

    <div class="focus-shell discovery-shell">
      <div class="focus-main">
        <div class="feed-bar">
          <div class="feed-bar__sorts" role="group" aria-label="动态排序">
            <button
              v-for="item in sorts"
              :key="item.value"
              type="button"
              class="filter-chip"
              :class="{ 'is-active': sortBy === item.value }"
              :aria-pressed="sortBy === item.value"
              @click="sortBy = item.value"
            >
              {{ item.label }}
            </button>
          </div>

          <div v-if="topics.length" class="feed-bar__topics" aria-label="热门话题">
            <span class="feed-bar__label">热门话题</span>
            <button
              v-for="item in topics.slice(0, 8)"
              :key="item"
              type="button"
              class="feed-bar__topic"
              :aria-pressed="tag === item"
              @click="toggleTopic(item)"
            >
              #{{ item }}
            </button>
          </div>

          <button type="button" class="quiet-control feed-bar__compose" @click="compose">
            <PenLine :size="14" aria-hidden="true" />
            发动态
          </button>
        </div>

        <ContentFeed :sort-by="sortBy" @topic="toggleTopic" />
      </div>

      <aside class="focus-rail" aria-label="社区热议">
        <RecommendationsPanel posts-only />
      </aside>
    </div>
  </section>
</template>

<style scoped>
.discovery-shell {
  grid-template-columns: minmax(0, 760px) minmax(0, 260px);
  justify-content: center;
}

.feed-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 12px;
  padding: 2px 0 10px;
}

.feed-bar__sorts {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.feed-bar__topics {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.feed-bar__topics::-webkit-scrollbar {
  display: none;
}

.feed-bar__label {
  flex-shrink: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.feed-bar__topic {
  flex-shrink: 0;
  padding: 0;
  border: 0;
  background: none;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  font-weight: 500;
  white-space: nowrap;
  transition: color var(--transition-fast);
}

.feed-bar__topic:hover,
.feed-bar__topic[aria-pressed='true'] {
  color: var(--color-brand);
}

.feed-bar__compose {
  margin-left: auto;
  height: 32px;
  padding-inline: 11px;
  font-size: var(--font-size-xs);
  font-weight: 600;
  flex-shrink: 0;
}

@media (max-width: 1180px) {
  .discovery-shell {
    grid-template-columns: minmax(0, 760px);
  }
}

@media (max-width: 900px) {
  .feed-bar {
    padding-top: 0;
  }

  .feed-bar__topics {
    order: 3;
    width: 100%;
  }

  .feed-bar__compose {
    height: 30px;
  }
}
</style>
