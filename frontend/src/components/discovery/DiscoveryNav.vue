<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Bookmark, Flame, GraduationCap, Hash, LayoutGrid, MessageSquare, PackageOpen, PenLine, Users } from '@lucide/vue'
import { getRecommendedTags } from '@/api/community'
import { campusPresets } from '@/constants/campus'
import { rewardTypes, taskCategories } from '@/constants/task'
import type { FeedView } from '@/components/discovery/ContentFeed.vue'

const props = defineProps<{ view: FeedView }>()
const emit = defineEmits<{ view: [value: FeedView] }>()
const route = useRoute()
const router = useRouter()

const topics = ref<string[]>([])

onMounted(async () => {
  try {
    topics.value = (await getRecommendedTags()).slice(0, 8)
  } catch {
    topics.value = []
  }
})

const categories = Object.entries(taskCategories) as [keyof typeof taskCategories, string][]
const rewards = Object.entries(rewardTypes) as [keyof typeof rewardTypes, string][]
const categoryIcons = {
  ERRAND: PackageOpen,
  AGENCY: PenLine,
  TUTORING: GraduationCap
} as const

/** 求助视图下的筛选只改 query，切走视图时一并清掉，避免条件带到别的流里。 */
function choose(key: 'category' | 'campus' | 'rewardType', value?: string, current?: string) {
  const next = value === current ? undefined : value
  void router.replace({ query: { ...route.query, [key]: next } })
}

const category = computed(() => typeof route.query.category === 'string' ? route.query.category : undefined)
const campus = computed(() => typeof route.query.campus === 'string' ? route.query.campus : undefined)
const rewardType = computed(() => typeof route.query.rewardType === 'string' ? route.query.rewardType : undefined)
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

    <template v-if="props.view === 'tasks'">
      <div class="side-nav__section" role="group" aria-label="任务品类">
        <p class="side-nav__label">品类</p>
        <button
          type="button"
          class="side-nav__item"
          :aria-pressed="!category"
          @click="choose('category', undefined)"
        >
          <LayoutGrid :size="15" aria-hidden="true" />全部
        </button>
        <button
          v-for="[value, label] in categories"
          :key="value"
          type="button"
          class="side-nav__item"
          :aria-pressed="category === value"
          @click="choose('category', value, category)"
        >
          <component :is="categoryIcons[value]" :size="15" aria-hidden="true" />{{ label }}
        </button>
      </div>

      <div class="side-nav__section" role="group" aria-label="所在校区">
        <p class="side-nav__label">校区</p>
        <div class="rail-chips">
          <button
            type="button"
            class="filter-chip"
            :class="{ 'is-active': !campus }"
            :aria-pressed="!campus"
            @click="choose('campus', undefined)"
          >
            不限
          </button>
          <button
            v-for="item in campusPresets"
            :key="item"
            type="button"
            class="filter-chip"
            :class="{ 'is-active': campus === item }"
            :aria-pressed="campus === item"
            @click="choose('campus', item, campus)"
          >
            {{ item }}
          </button>
        </div>
      </div>

      <div class="side-nav__section" role="group" aria-label="报酬方式">
        <p class="side-nav__label">报酬</p>
        <div class="rail-chips">
          <button
            type="button"
            class="filter-chip"
            :class="{ 'is-active': !rewardType }"
            :aria-pressed="!rewardType"
            @click="choose('rewardType', undefined)"
          >
            不限
          </button>
          <button
            v-for="[value, label] in rewards"
            :key="value"
            type="button"
            class="filter-chip"
            :class="{ 'is-active': rewardType === value }"
            :aria-pressed="rewardType === value"
            @click="choose('rewardType', value, rewardType)"
          >
            {{ label }}
          </button>
        </div>
      </div>
    </template>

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
        :to="{ name: 'home', query: { view: 'posts', tag: topic } }"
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

.rail-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding-inline: 10px;
}

@media (max-width: 900px) {
  .discovery-nav {
    position: static;
    display: grid;
    gap: 6px;
    max-height: none;
    overflow: visible;
    padding-bottom: 4px;
  }

  .discovery-nav .side-nav__section {
    display: flex;
    flex-wrap: nowrap;
    align-items: center;
    gap: 6px;
    padding: 0;
    overflow-x: auto;
    scrollbar-width: none;
  }

  .discovery-nav .side-nav__section::-webkit-scrollbar {
    display: none;
  }

  .discovery-nav .side-nav__label,
  .discovery-nav .side-nav__section:last-child {
    display: none;
  }

  .discovery-nav .side-nav__item,
  .discovery-nav .side-nav__topic {
    width: auto;
    flex-shrink: 0;
    white-space: nowrap;
    padding: 6px 12px;
    border-color: var(--color-border-soft);
  }

  .discovery-nav .rail-chips {
    display: contents;
  }
}
</style>
