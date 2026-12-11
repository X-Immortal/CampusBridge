<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter, type LocationQueryRaw } from 'vue-router'
import banner from '@/assets/illustrations/campus-banner.svg'
import ContentFeed, { type FeedView } from '@/components/discovery/ContentFeed.vue'
import DiscoveryNav from '@/components/discovery/DiscoveryNav.vue'
import CheckInCard from '@/components/discovery/CheckInCard.vue'
import UrgentPanel from '@/components/discovery/UrgentPanel.vue'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'
import TaskMineRail from '@/components/task/TaskMineRail.vue'
import { useSessionStore } from '@/stores/session'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()

const views: FeedView[] = ['latest', 'following', 'tasks', 'posts']
const view = computed<FeedView>(() => {
  const raw = route.query.view
  return typeof raw === 'string' && views.includes(raw as FeedView) ? raw as FeedView : 'latest'
})
const tag = computed(() => typeof route.query.tag === 'string' ? route.query.tag : undefined)

const taskFilterKeys = ['category', 'campus', 'rewardType', 'sort'] as const

/** 求助视图的筛选只属于该视图，切走时清掉，避免条件带到别的流里。 */
function chooseView(next: FeedView) {
  const query: LocationQueryRaw = { ...route.query, view: next === 'latest' ? undefined : next }
  if (next !== 'tasks') taskFilterKeys.forEach(key => { delete query[key] })
  void router.push({ name: 'home', query })
}

function toggleTopic(next?: string) {
  void router.push({ name: 'home', query: { ...route.query, tag: next === tag.value ? undefined : next } })
}
</script>

<template>
  <section class="discovery-page">
    <div class="focus-shell">
      <DiscoveryNav class="discovery-page__nav" :view="view" @view="chooseView" />

      <div class="focus-main">
        <header v-if="!tag" class="discovery-hero">
          <div class="discovery-hero__copy">
            <p class="discovery-hero__kicker">发现</p>
            <h1 class="discovery-hero__title">校园里正在发生的事</h1>
            <p class="discovery-hero__lede">
              关注的同学发了什么、谁在等一个顺路的人，都按时间排在这里。看完可以直接回复，也可以把线索留给需要的人。
            </p>
          </div>
          <div class="discovery-hero__art">
            <img :src="banner" alt="" decoding="async" />
          </div>
        </header>

        <div class="feed-surface">
          <ContentFeed :view="view" @topic="toggleTopic" />
        </div>
      </div>

      <aside class="focus-rail discovery-rail" :aria-label="view === 'tasks' ? '我的任务与近期截止' : '签到与近期截止'">
        <template v-if="view === 'tasks'">
          <TaskMineRail v-if="session.identity" />
          <UrgentPanel />
        </template>
        <template v-else>
          <CheckInCard />
          <UrgentPanel />
          <RecommendationsPanel posts-only />
        </template>
      </aside>
    </div>
  </section>
</template>

<style scoped>
.discovery-hero {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  align-items: center;
  gap: 24px;
  padding: 8px 20px 22px;
}

.discovery-hero__copy {
  display: grid;
  gap: 8px;
  min-width: 0;
}

.discovery-hero__kicker {
  margin: 0;
  font-size: var(--font-size-xs);
  font-weight: 700;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  color: var(--color-brand);
}

.discovery-hero__title {
  margin: 0;
  font-size: 1.72rem;
  font-weight: 750;
  line-height: 1.28;
  letter-spacing: -0.024em;
  color: var(--color-text);
}

.discovery-hero__lede {
  margin: 0;
  max-width: 34ch;
  font-size: var(--font-size-sm);
  line-height: 1.7;
  color: var(--color-text-secondary);
}

.discovery-hero__art {
  overflow: hidden;
  border-radius: 14px;
  aspect-ratio: 16 / 10;
  background: var(--color-surface-subtle);
}

.discovery-hero__art img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.feed-surface {
  min-width: 0;
}

.discovery-rail {
  display: grid;
  gap: 12px;
  align-content: start;
}

@media (max-width: 1180px) {
  .discovery-hero {
    padding-inline: 4px;
  }
}

@media (max-width: 900px) {
  /* 窄屏首屏只留给内容：横幅和说明文字收起，标题一行交代位置。 */
  .discovery-hero {
    grid-template-columns: minmax(0, 1fr);
    gap: 0;
    padding: 2px 4px 10px;
  }

  .discovery-hero__art,
  .discovery-hero__lede {
    display: none;
  }

  .discovery-hero__copy {
    gap: 4px;
  }

  .discovery-hero__title {
    font-size: 1.32rem;
  }

  .discovery-page__nav {
    order: -1;
  }
}
</style>
