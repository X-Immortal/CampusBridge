<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import banner from '@/assets/illustrations/campus-banner.svg'
import { discoveryQuery, feedView, followingOnly, type FeedView } from '@/composables/discovery'
import ContentFeed from '@/components/discovery/ContentFeed.vue'
import DiscoveryNav from '@/components/discovery/DiscoveryNav.vue'
import PeopleResults from '@/components/discovery/PeopleResults.vue'
import UrgentPanel from '@/components/discovery/UrgentPanel.vue'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'

const route = useRoute()
const router = useRouter()

const view = computed(() => feedView(route.query))
const browsing = computed(() => view.value === 'latest' && !followingOnly(route.query) && !route.query.q)
function chooseView(next: FeedView) {
  void router.push({ name: 'home', query: discoveryQuery(route.query, next) })
}

function toggleTopic(next?: string) {
  const tag = next === route.query.tag ? undefined : next
  void router.push({ name: 'home', query: { ...discoveryQuery(route.query, 'posts'), tag } })
}
</script>

<template>
  <section class="discovery-page">
    <div class="focus-shell" :class="{ 'focus-shell--results': !browsing }">
      <DiscoveryNav class="discovery-page__nav" :view="view" @view="chooseView" />

      <div class="focus-main">
        <header v-if="browsing" class="discovery-hero">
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
          <PeopleResults v-if="view === 'people'" />
          <ContentFeed v-else :view="view" @topic="toggleTopic" />
        </div>
      </div>

      <aside v-if="browsing" class="focus-rail discovery-rail" aria-label="近期截止与推荐">
        <UrgentPanel />
        <RecommendationsPanel posts-only />
      </aside>
    </div>
  </section>
</template>

<style scoped>
@media (min-width: 901px) {
  .focus-shell--results { grid-template-columns: 200px minmax(0, 820px); justify-content: center; }
}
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
