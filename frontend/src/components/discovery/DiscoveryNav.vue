<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { Bookmark, Flame, Hash, MessageSquare, PenLine, Users } from '@lucide/vue'
import { getRecommendedTags } from '@/api/community'
import type { FeedView } from '@/components/discovery/ContentFeed.vue'

defineProps<{ view: FeedView }>()
const emit = defineEmits<{ view: [value: FeedView] }>()

const topics = ref<string[]>([])

onMounted(async () => {
  try {
    topics.value = (await getRecommendedTags()).slice(0, 8)
  } catch {
    topics.value = []
  }
})
</script>

<template>
  <nav class="side-nav discovery-nav" aria-label="发现页导航">
    <div class="side-nav__section">
      <p class="side-nav__label">看什么</p>
      <button
        type="button"
        class="side-nav__item"
        :aria-pressed="view === 'following'"
        @click="emit('view', 'following')"
      >
        <Users :size="15" aria-hidden="true" />关注流
      </button>
      <button
        type="button"
        class="side-nav__item"
        :aria-pressed="view === 'latest'"
        @click="emit('view', 'latest')"
      >
        <Flame :size="15" aria-hidden="true" />最新
      </button>
      <button
        type="button"
        class="side-nav__item"
        :aria-pressed="view === 'tasks'"
        @click="emit('view', 'tasks')"
      >
        <PenLine :size="15" aria-hidden="true" />只看求助
      </button>
      <button
        type="button"
        class="side-nav__item"
        :aria-pressed="view === 'posts'"
        @click="emit('view', 'posts')"
      >
        <MessageSquare :size="15" aria-hidden="true" />只看帖子
      </button>
    </div>

    <div class="side-nav__section">
      <p class="side-nav__label">我的</p>
      <router-link class="side-nav__item" :to="{ name: 'my-posts' }">
        <PenLine :size="15" aria-hidden="true" />我的帖子
      </router-link>
      <router-link class="side-nav__item" :to="{ name: 'replied-posts' }">
        <MessageSquare :size="15" aria-hidden="true" />我回复的
      </router-link>
      <router-link class="side-nav__item" :to="{ name: 'marked-posts' }">
        <Bookmark :size="15" aria-hidden="true" />我收藏的
      </router-link>
    </div>

    <div v-if="topics.length" class="side-nav__section">
      <p class="side-nav__label">热门话题</p>
      <router-link
        v-for="topic in topics"
        :key="topic"
        class="side-nav__topic"
        :to="{ name: 'posts', query: { tag: topic } }"
      >
        <Hash :size="13" aria-hidden="true" />{{ topic }}
      </router-link>
    </div>
  </nav>
</template>

<style scoped>
.discovery-nav {
  position: sticky;
  top: calc(var(--header-offset, 60px) + 20px);
  max-height: calc(100dvh - var(--header-offset, 60px) - 36px);
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: var(--color-border) transparent;
}

.discovery-nav :deep(.side-nav__item svg),
.discovery-nav :deep(.side-nav__topic svg) {
  flex-shrink: 0;
  color: var(--color-text-muted);
}

.discovery-nav :deep(a.side-nav__item) {
  color: var(--color-text-secondary);
}

@media (max-width: 900px) {
  .discovery-nav {
    position: static;
    display: flex;
    gap: 6px;
    max-height: none;
    overflow: visible;
    padding-bottom: 4px;
    overflow-x: auto;
    scrollbar-width: none;
  }

  .discovery-nav::-webkit-scrollbar {
    display: none;
  }

  .discovery-nav .side-nav__section {
    display: flex;
    gap: 6px;
  }

  .discovery-nav .side-nav__label,
  .discovery-nav .side-nav__section:last-child {
    display: none;
  }

  .discovery-nav .side-nav__item {
    width: auto;
    white-space: nowrap;
    border-color: var(--color-border-soft);
  }
}
</style>
