<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { usePostTopics } from '@/composables/postTopics'
import ContentFeed from '@/components/discovery/ContentFeed.vue'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'

const route = useRoute()
const router = useRouter()
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)
const { topics, loadTopics } = usePostTopics()
void loadTopics()

function toggleTopic(next?: string) {
  void router.push({ name: 'home', query: { ...route.query, tag: next === tag.value ? undefined : next } })
}
</script>

<template>
  <section class="browse-page">
    <h1 class="sr-only">发现</h1>

    <div class="focus-shell discovery-shell">
      <div class="focus-main">
        <div v-if="topics.length" class="feed-bar" aria-label="热门话题">
          <span class="feed-bar__label">热门话题</span>
          <div class="feed-bar__topics">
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
        </div>

        <ContentFeed @topic="toggleTopic" />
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
  align-items: baseline;
  gap: 12px;
  padding: 2px 0 10px;
}

.feed-bar__topics {
  display: flex;
  align-items: baseline;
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

@media (max-width: 1180px) {
  .discovery-shell {
    grid-template-columns: minmax(0, 760px);
  }
}

@media (max-width: 900px) {
  .feed-bar {
    padding-top: 0;
  }
}
</style>
